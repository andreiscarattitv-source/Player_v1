package com.iptvplayer.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iptvplayer.app.data.Account
import com.iptvplayer.app.data.ApiException
import com.iptvplayer.app.data.Credentials
import com.iptvplayer.app.data.EpisodeInfo
import com.iptvplayer.app.data.HistoryEntry
import com.iptvplayer.app.data.Item
import com.iptvplayer.app.data.Kind
import com.iptvplayer.app.data.SeriesDetail
import com.iptvplayer.app.data.Store
import com.iptvplayer.app.data.VodDetail
import com.iptvplayer.app.data.XtreamApi
import com.iptvplayer.app.data.normalizeBaseUrl
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val HISTORY_LIMIT = 20

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store(app)
    private var api: XtreamApi? = null
    private var accountKey = ""

    private val _session = MutableStateFlow<Session>(Session.Loading)
    val session: StateFlow<Session> = _session.asStateFlow()

    private val _credentials = MutableStateFlow<Credentials?>(null)
    val credentials: StateFlow<Credentials?> = _credentials.asStateFlow()

    private val _prefill = MutableStateFlow<Credentials?>(null)
    val prefill: StateFlow<Credentials?> = _prefill.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _lists = MutableStateFlow<Map<Kind, ListState>>(emptyMap())
    val lists: StateFlow<Map<Kind, ListState>> = _lists.asStateFlow()

    private val _favorites = MutableStateFlow<List<Item>>(emptyList())
    val favorites: StateFlow<List<Item>> = _favorites.asStateFlow()

    val favoriteKeys: StateFlow<Set<String>> = _favorites
        .map { list -> list.map { it.key }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _liveFormat = MutableStateFlow("ts")
    val liveFormat: StateFlow<String> = _liveFormat.asStateFlow()

    private val _selected = MutableStateFlow<Item?>(null)
    val selected: StateFlow<Item?> = _selected.asStateFlow()

    private val _movieDetail = MutableStateFlow<VodDetail?>(null)
    val movieDetail: StateFlow<VodDetail?> = _movieDetail.asStateFlow()

    private val _seriesDetail = MutableStateFlow<Loadable<SeriesDetail>?>(null)
    val seriesDetail: StateFlow<Loadable<SeriesDetail>?> = _seriesDetail.asStateFlow()

    init {
        _liveFormat.value = store.liveFormat()
        val saved = store.loadCredentials()
        if (saved == null) {
            _session.value = Session.LoggedOut
        } else {
            _prefill.value = saved
            viewModelScope.launch {
                try {
                    val account = open(saved)
                    _session.value = Session.LoggedIn(account)
                } catch (e: ApiException) {
                    _loginError.value = e.message
                    _session.value = Session.LoggedOut
                }
            }
        }
    }

    /** Autentica e, só se der certo, troca a conexão atual. */
    private suspend fun open(c: Credentials): Account {
        val newApi = XtreamApi(c)
        val account = newApi.authenticate()
        api = newApi
        accountKey = c.accountKey
        _credentials.value = c
        resetBrowsing()
        _favorites.value = store.favorites(accountKey)
        _history.value = store.history(accountKey)
        return account
    }

    private fun resetBrowsing() {
        _lists.value = emptyMap()
        _selected.value = null
        _movieDetail.value = null
        _seriesDetail.value = null
    }

    fun login(url: String, user: String, pass: String) {
        if (_busy.value) return
        val c = Credentials(normalizeBaseUrl(url), user.trim(), pass)
        if (c.baseUrl.isEmpty() || c.username.isEmpty() || c.password.isEmpty()) {
            _loginError.value = "Preencha URL, usuário e senha."
            return
        }
        viewModelScope.launch {
            _busy.value = true
            _loginError.value = null
            try {
                val account = open(c)
                store.saveCredentials(c)
                _session.value = Session.LoggedIn(account)
            } catch (e: ApiException) {
                _loginError.value = e.message
            } finally {
                _busy.value = false
            }
        }
    }

    /** Settings: troca URL/usuário/senha. Senha em branco mantém a atual. */
    fun changeConnection(url: String, user: String, pass: String, onResult: (String?) -> Unit) {
        val current = _credentials.value
        val c = Credentials(
            normalizeBaseUrl(url),
            user.trim(),
            if (pass.isEmpty()) current?.password.orEmpty() else pass,
        )
        if (c.baseUrl.isEmpty() || c.username.isEmpty() || c.password.isEmpty()) {
            onResult("Preencha URL, usuário e senha.")
            return
        }
        viewModelScope.launch {
            try {
                val account = open(c)
                store.saveCredentials(c)
                _session.value = Session.LoggedIn(account)
                onResult(null)
            } catch (e: ApiException) {
                onResult(e.message)
            }
        }
    }

    fun refreshAccount() {
        val a = api ?: return
        viewModelScope.launch {
            try {
                val account = a.authenticate()
                if (api === a) _session.value = Session.LoggedIn(account)
            } catch (e: ApiException) {
                // mantém os dados já exibidos
            }
        }
    }

    fun logout() {
        store.clearCredentials()
        _prefill.value = _credentials.value?.copy(password = "")
        api = null
        accountKey = ""
        _credentials.value = null
        _favorites.value = emptyList()
        _history.value = emptyList()
        resetBrowsing()
        _loginError.value = null
        _session.value = Session.LoggedOut
    }

    fun ensureLoaded(kind: Kind, force: Boolean = false) {
        val a = api ?: return
        val current = _lists.value[kind]
        if (current != null && (current.loading || (current.loaded && !force))) return
        setList(kind) { (it ?: ListState()).copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val (cats, items) = coroutineScope {
                    val c = async { a.categories(kind) }
                    val i = async { a.items(kind) }
                    c.await() to i.await()
                }
                if (api === a) setList(kind) { ListState(categories = cats, items = items, loaded = true) }
            } catch (e: ApiException) {
                if (api === a) setList(kind) { ListState(error = e.message) }
            } catch (e: OutOfMemoryError) {
                if (api === a) setList(kind) { ListState(error = "Lista grande demais para a memória do aparelho.") }
            }
        }
    }

    private fun setList(kind: Kind, f: (ListState?) -> ListState) {
        _lists.update { it + (kind to f(it[kind])) }
    }

    fun openMovie(item: Item) {
        _selected.value = item
        _movieDetail.value = null
        val a = api ?: return
        viewModelScope.launch {
            try {
                val d = a.vodInfo(item)
                if (_selected.value?.key == item.key) _movieDetail.value = d
            } catch (e: ApiException) {
                // sem detalhes extras; a tela mostra só o básico
            }
        }
    }

    fun openSeries(item: Item) {
        _selected.value = item
        _seriesDetail.value = Loadable.Loading
        val a = api ?: return
        viewModelScope.launch {
            try {
                val d = a.seriesInfo(item)
                if (_selected.value?.key == item.key) _seriesDetail.value = Loadable.Ready(d)
            } catch (e: ApiException) {
                if (_selected.value?.key == item.key) {
                    _seriesDetail.value = Loadable.Failed(e.message ?: "Erro ao carregar a série.")
                }
            }
        }
    }

    fun closeDetail() {
        _selected.value = null
        _movieDetail.value = null
        _seriesDetail.value = null
    }

    fun urlsFor(item: Item): List<String> = api?.streamUrls(item, _liveFormat.value).orEmpty()

    fun episodeItem(series: Item, ep: EpisodeInfo): Item = Item(
        kind = Kind.EPISODE,
        id = ep.id,
        name = "${series.name} - T${ep.season}E${ep.number}",
        icon = ep.icon ?: series.icon,
        ext = ep.ext,
    )

    fun markWatched(item: Item) {
        val entry = HistoryEntry(item, System.currentTimeMillis())
        val updated = (listOf(entry) + _history.value.filter { it.item.key != item.key })
            .take(HISTORY_LIMIT)
        _history.value = updated
        store.saveHistory(accountKey, updated)
    }

    fun clearHistory() {
        _history.value = emptyList()
        store.saveHistory(accountKey, emptyList())
    }

    fun toggleFavorite(item: Item) {
        if (item.kind != Kind.LIVE && item.kind != Kind.MOVIE) return
        val list = _favorites.value
        val updated = if (list.any { it.key == item.key }) {
            list.filter { it.key != item.key }
        } else {
            list + item
        }
        _favorites.value = updated
        store.saveFavorites(accountKey, updated)
    }

    fun setLiveFormat(format: String) {
        _liveFormat.value = format
        store.setLiveFormat(format)
    }
}
