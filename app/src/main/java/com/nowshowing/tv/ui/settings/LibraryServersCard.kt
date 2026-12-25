package com.nowshowing.tv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nowshowing.tv.R
import com.nowshowing.tv.library.JellyfinLogin
import com.nowshowing.tv.library.LibraryServerStore
import com.nowshowing.tv.library.ServerAddress
import com.nowshowing.tv.library.ServerRefused
import com.nowshowing.tv.ui.common.NsActionButton
import com.nowshowing.tv.ui.theme.NsDestructive
import com.nowshowing.tv.ui.theme.NsSeparator
import com.nowshowing.tv.ui.theme.NsShape
import com.nowshowing.tv.ui.theme.NsSurface1
import com.nowshowing.tv.ui.theme.NsTextPrimary
import com.nowshowing.tv.ui.theme.NsTextSecondary
import com.nowshowing.tv.ui.theme.NsTypography
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun LibraryServersCard() {
    val context = LocalContext.current
    val store = remember { LibraryServerStore(context) }
    var servers by remember { mutableStateOf(store.servers()) }
    var adding by remember { mutableStateOf(false) }
    if (adding) AddServerDialog(store) { adding = false; servers = store.servers() }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(NsShape.cardRadius)).background(NsSurface1)
            .border(1.dp, NsSeparator, RoundedCornerShape(NsShape.cardRadius)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.servers_title), style = NsTypography.Caption, color = NsTextPrimary, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.servers_body), style = NsTypography.Micro, color = NsTextSecondary)
        servers.forEachIndexed { index, server ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(server.name, style = NsTypography.Caption, color = NsTextPrimary)
                    Text(server.url, style = NsTypography.Micro, color = NsTextSecondary)
                }
                NsActionButton(stringResource(R.string.servers_up), null, enabled = index > 0) { store.moveUp(server.id); servers = store.servers() }
                NsActionButton(stringResource(R.string.servers_remove), null) { store.remove(server.id); servers = store.servers() }
            }
        }
        NsActionButton(stringResource(R.string.servers_add), null, isAccent = true) { adding = true }
    }
}

@Composable
private fun AddServerDialog(store: LibraryServerStore, onClose: () -> Unit) {
    var address by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()

    fun connect() {
        val url = ServerAddress.normalize(address)
        if (url == null) { error = R.string.servers_bad_address; return }
        busy = true
        error = null
        scope.launch {
            try {
                store.save(JellyfinLogin.signIn(url, username.trim(), password, store.deviceId))
                onClose()
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                error = if (e is ServerRefused && e.code in 400..403) R.string.servers_bad_login else R.string.servers_no_answer
            }
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.servers_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(address, { address = it }, label = { Text(stringResource(R.string.servers_address)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next))
                OutlinedTextField(username, { username = it }, label = { Text(stringResource(R.string.servers_username)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                OutlinedTextField(password, { password = it }, label = { Text(stringResource(R.string.servers_password)) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done))
                error?.let { Text(stringResource(it), style = NsTypography.Micro, color = NsDestructive) }
            }
        },
        confirmButton = {
            NsActionButton(stringResource(if (busy) R.string.servers_connecting else R.string.servers_connect), null, isAccent = true,
                enabled = !busy && address.isNotBlank() && username.isNotBlank()) { connect() }
        },
        dismissButton = { NsActionButton(stringResource(R.string.servers_cancel), null, onClick = onClose) }
    )
}
