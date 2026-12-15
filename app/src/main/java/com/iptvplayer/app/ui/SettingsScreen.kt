@file:OptIn(ExperimentalMaterial3Api::class)

package com.iptvplayer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvplayer.app.AppViewModel
import com.iptvplayer.app.HISTORY_LIMIT
import com.iptvplayer.app.data.Account
import com.iptvplayer.app.data.Credentials
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun statusLabel(account: Account): String {
    if (account.isExpired) return "Expirada"
    return when (account.status.lowercase()) {
        "active" -> "Ativa"
        "expired" -> "Expirada"
        "banned" -> "Bloqueada"
        "disabled" -> "Desativada"
        else -> account.status
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 16.dp))
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, account: Account) {
    val context = LocalContext.current
    val creds by vm.credentials.collectAsStateWithLifecycle()
    val liveFormat by vm.liveFormat.collectAsStateWithLifecycle()
    var showEdit by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refreshAccount() }

    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR")) }
    val version = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "-"
        } catch (e: Exception) {
            "-"
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall)

        SectionCard("Detalhes da conta") {
            InfoRow("Usuário", account.username)
            InfoRow("Status", statusLabel(account))
            val exp = account.expiresAtMillis
            InfoRow("Vencimento", if (exp == null) "Sem vencimento" else dateFormat.format(Date(exp)))
            if (exp != null) {
                val days = (exp - System.currentTimeMillis()) / 86_400_000L
                InfoRow("Dias restantes", if (exp < System.currentTimeMillis()) "Expirada" else "$days")
            }
            account.createdAtMillis?.let { InfoRow("Criada em", dateFormat.format(Date(it))) }
            if (account.maxConnections != null) {
                InfoRow("Conexões", "${account.activeConnections ?: 0} de ${account.maxConnections}")
            }
            InfoRow("Teste grátis", if (account.isTrial) "Sim" else "Não")
            creds?.let { InfoRow("Servidor", it.baseUrl) }
            account.serverTimezone?.let { InfoRow("Fuso do servidor", it) }
        }

        SectionCard("Conexão") {
            Text(
                "Altere a URL, o usuário ou a senha. A nova conexão é testada antes de ser salva.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { showEdit = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Alterar URL, usuário e senha")
            }
        }

        SectionCard("Reprodução") {
            Text("Formato dos canais ao vivo", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = liveFormat == "ts",
                    onClick = { vm.setLiveFormat("ts") },
                    label = { Text("TS (padrão)") },
                )
                FilterChip(
                    selected = liveFormat == "m3u8",
                    onClick = { vm.setLiveFormat("m3u8") },
                    label = { Text("HLS (m3u8)") },
                )
            }
            OutlinedButton(onClick = { vm.clearHistory() }, modifier = Modifier.fillMaxWidth()) {
                Text("Limpar histórico (últimos $HISTORY_LIMIT)")
            }
        }

        OutlinedButton(onClick = { vm.logout() }, modifier = Modifier.fillMaxWidth()) {
            Text("Sair da conta")
        }
        Text(
            "Versão $version",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }

    if (showEdit) {
        EditConnectionDialog(
            current = creds,
            onDismiss = { showEdit = false },
            onSave = { url, user, pass, done -> vm.changeConnection(url, user, pass, done) },
        )
    }
}

@Composable
private fun EditConnectionDialog(
    current: Credentials?,
    onDismiss: () -> Unit,
    onSave: (url: String, user: String, pass: String, done: (String?) -> Unit) -> Unit,
) {
    var url by remember { mutableStateOf(current?.baseUrl.orEmpty()) }
    var user by remember { mutableStateOf(current?.username.orEmpty()) }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text("Alterar conexão") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL do servidor") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    label = { Text("Usuário") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Nova senha") },
                    supportingText = { Text("Deixe em branco para manter a atual") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !working,
                onClick = {
                    working = true
                    error = null
                    onSave(url, user, pass) { result ->
                        working = false
                        if (result == null) onDismiss() else error = result
                    }
                },
            ) { Text(if (working) "Testando..." else "Salvar") }
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
