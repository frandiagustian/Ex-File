package com.exfile.explorer.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.exfile.explorer.ui.ExplorerViewModel
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.Properties

private val ANSI_REGEX = Regex("\\u001B\\[[;\\d]*[a-zA-Z]|\\u001B\\][^\\u0007]*\\u0007")

@Composable
fun SshTerminalScreen(vm: ExplorerViewModel) {
    val account by vm.activeSshAccount.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = remember { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }

    var terminalValue by remember { mutableStateOf(TextFieldValue("Connecting to SSH...\n")) }
    var commandInput by remember { mutableStateOf(TextFieldValue("")) }
    var isConnected by remember { mutableStateOf(false) }
    var shellOut by remember { mutableStateOf<OutputStream?>(null) }
    var sessionRef by remember { mutableStateOf<Session?>(null) }
    var channelRef by remember { mutableStateOf<ChannelShell?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<String>() }
    var historyIdx by remember { mutableStateOf(-1) }
    val outputScroll = rememberScrollState()

    fun appendTerminal(text: String) {
        val cleaned = ANSI_REGEX.replace(text, "")
        val combined = (terminalValue.text + cleaned).takeLast(24_000)
        terminalValue = TextFieldValue(text = combined, selection = TextRange.Zero)
    }

    LaunchedEffect(account?.id, account?.host, account?.port, account?.username, account?.passwordOrToken) {
        val acc = account ?: return@LaunchedEffect
        runCatching { channelRef?.disconnect() }
        runCatching { sessionRef?.disconnect() }
        isConnected = false
        terminalValue = TextFieldValue("Connecting to ${acc.username}@${acc.host}:${acc.port}...\n")
        withContext(Dispatchers.IO) {
            runCatching {
                val jsch = JSch()
                val session = jsch.getSession(acc.username, acc.host, acc.port)
                session.setPassword(acc.passwordOrToken)
                session.setConfig(Properties().apply { put("StrictHostKeyChecking", "no") })
                session.timeout = 15_000
                session.connect()
                val channel = session.openChannel("shell") as ChannelShell
                channel.setPty(true)
                channel.setPtyType("xterm")
                val input = channel.inputStream
                val out = channel.outputStream
                channel.connect(15_000)

                withContext(Dispatchers.Main) {
                    sessionRef = session
                    channelRef = channel
                    shellOut = out
                    isConnected = true
                    terminalValue = TextFieldValue("Connected to ${acc.username}@${acc.host}:${acc.port}\n")
                }

                val buf = ByteArray(4096)
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    val chunk = String(buf, 0, read, Charsets.UTF_8)
                    withContext(Dispatchers.Main) {
                        appendTerminal(chunk)
                    }
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    isConnected = false
                    appendTerminal("\n[SSH Error: ${err.message}]\n")
                }
            }
        }
    }

    LaunchedEffect(terminalValue.text.length) {
        outputScroll.animateScrollTo(outputScroll.maxValue)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { channelRef?.disconnect() }
            runCatching { sessionRef?.disconnect() }
        }
    }

    fun sendRaw(bytes: ByteArray) {
        val out = shellOut ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                out.write(bytes)
                out.flush()
            }
        }
    }

    fun sendCommand(cmd: String) {
        if (cmd.isNotBlank()) {
            history.add(0, cmd)
            historyIdx = -1
        }
        sendRaw((cmd + "\n").toByteArray(Charsets.UTF_8))
        commandInput = TextFieldValue("")
    }

    val hasSelection = !terminalValue.selection.collapsed
    val selectedText = if (hasSelection) {
        val start = minOf(terminalValue.selection.start, terminalValue.selection.end).coerceIn(0, terminalValue.text.length)
        val end = maxOf(terminalValue.selection.start, terminalValue.selection.end).coerceIn(0, terminalValue.text.length)
        terminalValue.text.substring(start, end)
    } else ""

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F17))
    ) {
        // PuTTY-style Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF131B29))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.navigateBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    account?.let { "${it.username}@${it.host}:${it.port}" } ?: "SSH Terminal",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    if (isConnected) "PuTTY SSH Connected (Drag teks untuk Salin/Timpa)" else "Disconnected",
                    color = if (isConnected) Color(0xFF4ADE80) else Color(0xFFF87171),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            IconButton(onClick = { showEditDialog = true }) {
                Icon(Icons.Default.Edit, "Edit User/Password", tint = Color(0xFF38BDF8))
            }
            IconButton(onClick = { terminalValue = TextFieldValue("") }) {
                Icon(Icons.Default.CleaningServices, "Clear", tint = Color(0xFF94A3B8))
            }
        }

        // Selectable Terminal Output (Drag to select -> instant Salin / Timpa / Hapus bar without Ctrl+C/V)
        BasicTextField(
            value = terminalValue,
            onValueChange = { newVal ->
                // Keep text read-only while allowing full drag selection
                if (newVal.text == terminalValue.text) {
                    terminalValue = newVal
                }
            },
            textStyle = TextStyle(
                color = Color(0xFFE2E8F0),
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp
            ),
            cursorBrush = SolidColor(Color(0xFF38BDF8)),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(outputScroll)
                .padding(12.dp)
        )

        // Floating Drag-Selection Context Bar (Salin, Tempel, Timpa, Hapus, Jalankan)
        if (hasSelection && selectedText.isNotEmpty()) {
            Surface(color = Color(0xFF1E293B), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            clipboard.setPrimaryClip(ClipData.newPlainText("SSH", selectedText))
                            vm.notifyMessage("Disalin ke clipboard")
                            terminalValue = terminalValue.copy(selection = TextRange.Zero)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                    ) {
                        Icon(Icons.Default.ContentCopy, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Salin")
                    }
                    OutlinedButton(onClick = {
                        commandInput = TextFieldValue(selectedText, TextRange(selectedText.length))
                        terminalValue = terminalValue.copy(selection = TextRange.Zero)
                    }) {
                        Text("Timpa Input", color = Color(0xFF38BDF8))
                    }
                    OutlinedButton(onClick = {
                        val combined = commandInput.text + selectedText
                        commandInput = TextFieldValue(combined, TextRange(combined.length))
                        terminalValue = terminalValue.copy(selection = TextRange.Zero)
                    }) {
                        Text("Tempel Input", color = Color(0xFF4ADE80))
                    }
                    OutlinedButton(onClick = {
                        sendCommand(selectedText)
                        terminalValue = terminalValue.copy(selection = TextRange.Zero)
                    }) {
                        Text("Jalankan", color = Color(0xFFFBBF24))
                    }
                    TextButton(onClick = {
                        terminalValue = terminalValue.copy(selection = TextRange.Zero)
                    }) {
                        Icon(Icons.Default.Delete, null, tint = Color(0xFFF87171))
                        Spacer(Modifier.width(4.dp))
                        Text("Batal", color = Color(0xFFF87171))
                    }
                }
            }
        }

        // Quick PuTTY Shortcut Keys (Paste, Copy All, Tab, Ctrl+C, History, Clear Input)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF162032))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TextButton(onClick = {
                val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                if (clipText.isNotEmpty()) {
                    val combined = commandInput.text + clipText
                    commandInput = TextFieldValue(combined, TextRange(combined.length))
                }
            }) {
                Icon(Icons.Default.ContentPaste, null, tint = Color(0xFF38BDF8))
                Spacer(Modifier.width(4.dp))
                Text("Tempel", color = Color(0xFF38BDF8))
            }
            TextButton(onClick = {
                val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                if (clipText.isNotEmpty()) {
                    commandInput = TextFieldValue(clipText, TextRange(clipText.length))
                }
            }) { Text("Timpa", color = Color(0xFFFBBF24)) }
            TextButton(onClick = { commandInput = TextFieldValue("") }) {
                Text("Hapus", color = Color(0xFFF87171))
            }
            TextButton(onClick = { sendRaw("\t".toByteArray()) }) { Text("TAB", color = Color.White) }
            TextButton(onClick = { sendRaw(byteArrayOf(3)) }) { Text("Ctrl+C", color = Color(0xFFF87171)) }
            TextButton(onClick = {
                if (history.isNotEmpty()) {
                    historyIdx = (historyIdx + 1).coerceAtMost(history.lastIndex)
                    val h = history[historyIdx]
                    commandInput = TextFieldValue(h, TextRange(h.length))
                }
            }) { Text("↑ Hist", color = Color(0xFF94A3B8)) }
        }

        // Command Input Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F172A))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                placeholder = { Text("Ketik perintah SSH...", color = Color(0xFF64748B)) },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontFamily = FontFamily.Monospace),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { sendCommand(commandInput.text) },
                enabled = isConnected
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, "Send")
            }
        }
    }

    if (showEditDialog && account != null) {
        val acc = account!!
        var editHost by remember(acc) { mutableStateOf(acc.host) }
        var editPort by remember(acc) { mutableStateOf(acc.port.toString()) }
        var editUser by remember(acc) { mutableStateOf(acc.username) }
        var editPass by remember(acc) { mutableStateOf(acc.passwordOrToken) }
        var passVisible by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Koneksi SSH") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editHost,
                        onValueChange = { editHost = it },
                        label = { Text("Host / IP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPort,
                        onValueChange = { editPort = it },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editUser,
                        onValueChange = { editUser = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPass,
                        onValueChange = { editPass = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passVisible = !passVisible }) {
                                Icon(
                                    if (passVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.updateSshCredentials(
                        accountId = acc.id,
                        host = editHost,
                        port = editPort.toIntOrNull() ?: 22,
                        username = editUser,
                        password = editPass
                    )
                    showEditDialog = false
                }) { Text("Simpan & Sambung") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Batal") }
            }
        )
    }
}
