@file:OptIn(ExperimentalMaterial3Api::class)

package com.iptvplayer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvplayer.app.AppViewModel
import com.iptvplayer.app.PlayerActivity
import com.iptvplayer.app.data.Account
import com.iptvplayer.app.data.Item
import com.iptvplayer.app.data.Kind

enum class NavTab(val label: String, val icon: ImageVector) {
    LIVE("Ao vivo", Icons.Default.LiveTv),
    MOVIES("Filmes", Icons.Default.Movie),
    SERIES("Séries", Icons.Default.VideoLibrary),
    LIBRARY("Minha lista", Icons.Default.Favorite),
    SETTINGS("Ajustes", Icons.Default.Settings),
}

@Composable
fun MainScreen(vm: AppViewModel, account: Account) {
    val context = LocalContext.current
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = NavTab.entries[tabIndex]
    val selected by vm.selected.collectAsStateWithLifecycle()

    val play: (Item) -> Unit = { item ->
        vm.markWatched(item)
        PlayerActivity.start(context, item.name, vm.urlsFor(item), item.kind == Kind.LIVE)
    }

    BackHandler(enabled = selected != null) { vm.closeDetail() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                NavTab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = {
                            vm.closeDetail()
                            tabIndex = t.ordinal
                        },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label, maxLines = 1, fontSize = 11.sp) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val sel = selected
            when {
                sel != null && sel.kind == Kind.MOVIE -> MovieDetailScreen(vm, sel, play)
                sel != null && sel.kind == Kind.SERIES -> SeriesDetailScreen(vm, sel, play)
                else -> when (tab) {
                    NavTab.LIVE -> BrowseScreen(vm, Kind.LIVE, play)
                    NavTab.MOVIES -> BrowseScreen(vm, Kind.MOVIE, play)
                    NavTab.SERIES -> BrowseScreen(vm, Kind.SERIES, play)
                    NavTab.LIBRARY -> LibraryScreen(vm, play)
                    NavTab.SETTINGS -> SettingsScreen(vm, account)
                }
            }
        }
    }
}
