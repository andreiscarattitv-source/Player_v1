package com.iptvplayer.app

import com.iptvplayer.app.data.Account
import com.iptvplayer.app.data.Category
import com.iptvplayer.app.data.Item

sealed interface Session {
    data object Loading : Session
    data object LoggedOut : Session
    data class LoggedIn(val account: Account) : Session
}

data class ListState(
    val loading: Boolean = false,
    val error: String? = null,
    val categories: List<Category> = emptyList(),
    val items: List<Item> = emptyList(),
    val loaded: Boolean = false,
)

sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>
    data class Ready<T>(val value: T) : Loadable<T>
    data class Failed(val message: String) : Loadable<Nothing>
}
