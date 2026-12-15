@file:OptIn(ExperimentalMaterial3Api::class)

package com.iptvplayer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvplayer.app.AppViewModel
import com.iptvplayer.app.ListState
import com.iptvplayer.app.data.Item
import com.iptvplayer.app.data.Kind

@Composable
fun BrowseScreen(vm: AppViewModel, kind: Kind, play: (Item) -> Unit) {
    val lists by vm.lists.collectAsStateWithLifecycle()
    val favKeys by vm.favoriteKeys.collectAsStateWithLifecycle()

    LaunchedEffect(kind) { vm.ensureLoaded(kind) }

    val state = lists[kind] ?: ListState(loading = true)
    var query by rememberSaveable(kind.name) { mutableStateOf("") }
    var category by rememberSaveable(kind.name) { mutableStateOf<String?>(null) }

    val shown = remember(state.items, query, category) {
        val q = query.trim()
        state.items.filter { item ->
            (category == null || item.categoryId == category) &&
                (q.isEmpty() || item.name.contains(q, ignoreCase = true))
        }
    }

    Column(Modifier.fillMaxSize()) {
        val clearButton: (@Composable () -> Unit)? = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { query = "" }) {
                    Icon(Icons.Default.Close, contentDescription = "Limpar busca")
                }
            }
        } else {
            null
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Buscar") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = clearButton,
                singleLine = true,
            )
            IconButton(onClick = { vm.ensureLoaded(kind, force = true) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Atualizar lista")
            }
        }

        if (state.categories.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = category == null,
                        onClick = { category = null },
                        label = { Text("Todos") },
                    )
                }
                items(state.categories) { c ->
                    FilterChip(
                        selected = category == c.id,
                        onClick = { category = c.id },
                        label = { Text(c.name, maxLines = 1) },
                    )
                }
            }
        }

        if (state.loading && state.items.isNotEmpty()) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading && state.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.error != null && state.items.isEmpty() ->
                    ErrorBox(state.error, onRetry = { vm.ensureLoaded(kind, force = true) })
                shown.isEmpty() -> CenteredText(
                    if (state.items.isEmpty()) "Nada disponível nesta seção." else "Nenhum resultado.",
                )
                kind == Kind.LIVE -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(shown) { item ->
                        ChannelRow(
                            item = item,
                            favorite = item.key in favKeys,
                            onFavorite = { vm.toggleFavorite(item) },
                            onClick = { play(item) },
                        )
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(130.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(shown) { item ->
                        PosterCard(
                            item = item,
                            favorite = item.key in favKeys,
                            onFavorite = if (kind == Kind.MOVIE) ({ vm.toggleFavorite(item) }) else null,
                            onClick = {
                                if (kind == Kind.MOVIE) vm.openMovie(item) else vm.openSeries(item)
                            },
                        )
                    }
                }
            }
        }
    }
}
