@file:OptIn(ExperimentalMaterial3Api::class)

package com.iptvplayer.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvplayer.app.AppViewModel
import com.iptvplayer.app.HISTORY_LIMIT
import com.iptvplayer.app.data.Item
import com.iptvplayer.app.data.Kind

@Composable
fun LibraryScreen(vm: AppViewModel, play: (Item) -> Unit) {
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val favKeys by vm.favoriteKeys.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Favoritos") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Últimos assistidos") })
        }
        if (tab == 0) {
            if (favorites.isEmpty()) {
                CenteredText("Toque no coração de um canal ou filme para salvá-lo aqui.")
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(favorites) { item ->
                        ChannelRow(
                            item = item,
                            favorite = true,
                            subtitle = item.kind.label(),
                            onFavorite = { vm.toggleFavorite(item) },
                            onClick = { play(item) },
                        )
                    }
                }
            }
        } else {
            if (history.isEmpty()) {
                CenteredText("Nada assistido ainda. Os últimos $HISTORY_LIMIT conteúdos aparecem aqui.")
            } else {
                Column(Modifier.fillMaxSize()) {
                    TextButton(
                        onClick = { vm.clearHistory() },
                        modifier = Modifier.align(Alignment.End).padding(horizontal = 8.dp),
                    ) { Text("Limpar histórico") }
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 8.dp)) {
                        items(history) { entry ->
                            val item = entry.item
                            val canFav = item.kind == Kind.LIVE || item.kind == Kind.MOVIE
                            ChannelRow(
                                item = item,
                                favorite = item.key in favKeys,
                                subtitle = item.kind.label(),
                                onFavorite = if (canFav) ({ vm.toggleFavorite(item) }) else null,
                                onClick = { play(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}
