package com.iptvplayer.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvplayer.app.AppViewModel
import com.iptvplayer.app.Session

@Composable
fun App(vm: AppViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    val current = session
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (current) {
            Session.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            Session.LoggedOut -> LoginScreen(vm)
            is Session.LoggedIn -> MainScreen(vm, current.account)
        }
    }
}
