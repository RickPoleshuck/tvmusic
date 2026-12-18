package com.pluckcode.tvmusic.ui

import com.pluckcode.tvmusic.R
import androidx.compose.ui.res.stringResource
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pluckcode.tvmusic.data.SftpAuth
import com.pluckcode.tvmusic.data.Source
import com.pluckcode.tvmusic.data.SourceStore
import com.pluckcode.tvmusic.data.TrackCache
import com.pluckcode.tvmusic.data.SourceType
import com.pluckcode.tvmusic.net.Connections
import com.pluckcode.tvmusic.net.KeyGen
import com.pluckcode.tvmusic.net.describe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EditSourceScreen(initial: Source, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var d by remember { mutableStateOf(initial) }
    var status by remember { mutableStateOf<String?>(null) }
    var showPublicKey by remember { mutableStateOf(false) }
    var showFolderFallback by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val isNew = SourceStore.get(initial.id) == null
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    val keyFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        }.getOrElse { status = ctx.getString(R.string.could_not_read_file, it.describe()); return@rememberLauncherForActivityResult }
        when {
            "PRIVATE KEY" in text || text.startsWith("PuTTY-User-Key-File") -> {
                d = d.copy(privateKey = text.trim(), auth = SftpAuth.KEY); status = ctx.getString(R.string.private_key_imported)
            }
            text.trimStart().startsWith("ssh-") || text.trimStart().startsWith("ecdsa-") -> {
                d = d.copy(publicKey = text.trim()); status = ctx.getString(R.string.public_key_imported)
            }
            else -> status = ctx.getString(R.string.not_ssh_key)
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        d = d.copy(treeUri = uri.toString(), path = "", name = d.name.ifBlank { uri.lastPathSegment?.substringAfterLast(':') ?: "" })
    }
    fun launchSafely(block: () -> Unit) = try {
        if (!hasRealHandler(ctx, Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"))) {
            throw ActivityNotFoundException()
        }
        block()
    } catch (_: ActivityNotFoundException) {
        status = ctx.getString(R.string.no_file_picker)
    }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(
                when (d.type) {
                    SourceType.SFTP -> if (isNew) R.string.add_sftp_server else R.string.edit_sftp_server
                    SourceType.SMB -> if (isNew) R.string.add_smb_share else R.string.edit_smb_share
                    else -> if (isNew) R.string.add_local_folder else R.string.edit_local_folder
                }
            ),
            style = MaterialTheme.typography.headlineMedium,
        )
        Field(stringResource(R.string.display_name_optional), d.name, { d = d.copy(name = it) }, Modifier.focusRequester(first))

        when (d.type) {
            SourceType.SFTP -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(stringResource(R.string.host), d.host, { d = d.copy(host = it) }, Modifier.weight(3f), type = KeyboardType.Uri)
                    Field(stringResource(R.string.port), d.port.toString(), { d = d.copy(port = it.filter(Char::isDigit).take(5).toIntOrNull() ?: 0) }, Modifier.weight(1f), type = KeyboardType.Number)
                }
                Field(stringResource(R.string.username), d.username, { d = d.copy(username = it) })
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.login_with))
                    TvCard({ d = d.copy(auth = SftpAuth.PASSWORD) }, selected = d.auth == SftpAuth.PASSWORD) {
                        Text((if (d.auth == SftpAuth.PASSWORD) "● " else "○ ") + stringResource(R.string.password))
                    }
                    TvCard({ d = d.copy(auth = SftpAuth.KEY) }, selected = d.auth == SftpAuth.KEY) {
                        Text((if (d.auth == SftpAuth.KEY) "● " else "○ ") + stringResource(R.string.key_auth))
                    }
                }
                if (d.auth == SftpAuth.PASSWORD) {
                    Field(stringResource(R.string.password), d.password, { d = d.copy(password = it) }, secret = true)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvButton(stringResource(R.string.import_key_file), { launchSafely { keyFilePicker.launch(arrayOf("*/*")) } }, icon = Icons.Filled.FileOpen)
                        TvButton(stringResource(R.string.generate_key), {
                            val kp = KeyGen.ed25519()
                            d = d.copy(privateKey = kp.privatePem, publicKey = kp.publicLine, passphrase = "")
                            showPublicKey = true
                        }, icon = Icons.Filled.Key)
                        if (d.publicKey.isNotBlank()) {
                            TvButton(stringResource(R.string.show_public_key), { showPublicKey = true }, icon = Icons.Filled.QrCode)
                        }
                    }
                    Field(
                        stringResource(R.string.private_key_label), d.privateKey,
                        { d = d.copy(privateKey = it) }, multiLine = true,
                    )
                    Field(stringResource(R.string.public_key_optional), d.publicKey, { d = d.copy(publicKey = it) })
                    Field(stringResource(R.string.key_passphrase), d.passphrase, { d = d.copy(passphrase = it) }, secret = true)
                }
                Field(stringResource(R.string.start_folder_home), d.path, { d = d.copy(path = it) })
                if (d.hostKeyFingerprint.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.trusted_host_key, d.hostKeyFingerprint), Modifier.weight(1f), fontFamily = FontFamily.Monospace)
                        TvButton(stringResource(R.string.forget_host_key), { d = d.copy(hostKeyFingerprint = "") })
                    }
                }
            }
            SourceType.SMB -> {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(stringResource(R.string.server_name_ip), d.host, { d = d.copy(host = it) }, Modifier.weight(3f), type = KeyboardType.Uri)
                    Field(stringResource(R.string.port), d.port.toString(), { d = d.copy(port = it.filter(Char::isDigit).take(5).toIntOrNull() ?: 0) }, Modifier.weight(1f), type = KeyboardType.Number)
                }
                Field(stringResource(R.string.share_name), d.share, { d = d.copy(share = it) })
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(stringResource(R.string.username_guest), d.username, { d = d.copy(username = it) }, Modifier.weight(1f))
                    Field(stringResource(R.string.domain), d.domain, { d = d.copy(domain = it) }, Modifier.weight(1f))
                }
                Field(stringResource(R.string.password), d.password, { d = d.copy(password = it) }, secret = true)
                Field(stringResource(R.string.start_folder_share), d.path, { d = d.copy(path = it) })
            }
            SourceType.FOLDER -> {
                Text(when {
                    d.treeUri.isNotBlank() -> stringResource(R.string.folder_label, Uri.parse(d.treeUri).lastPathSegment.orEmpty())
                    d.path.isNotBlank() -> stringResource(R.string.folder_label, d.path.trimEnd('/'))
                    else -> stringResource(R.string.no_folder_chosen)
                })
                TvButton(stringResource(R.string.choose_folder), {
                    // Many TVs ship without the system folder picker; fall back to choosing from the media library.
                    try {
                        if (hasRealHandler(ctx, Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))) folderPicker.launch(null)
                        else showFolderFallback = true
                    } catch (_: ActivityNotFoundException) { showFolderFallback = true }
                }, icon = Icons.Filled.FileOpen)
            }
            SourceType.LIBRARY -> {}
        }

        status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvButton(stringResource(R.string.save), {
                val err = validate(ctx, d)
                if (err != null) { status = err; return@TvButton }
                SourceStore.upsert(d)
                Connections.invalidate(d.id)
                TrackCache.clear(d.id)
                onDone()
            }, icon = Icons.Filled.Save)
            if (d.type == SourceType.SFTP || d.type == SourceType.SMB) {
                TvButton(stringResource(R.string.test_connection), {
                    validate(ctx, d)?.let { status = it; return@TvButton }
                    status = ctx.getString(R.string.connecting)
                    scope.launch {
                        status = withContext(Dispatchers.IO) {
                            runCatching { Connections.test(d) }.fold(
                                { r ->
                                    if (r.fingerprint.isNotEmpty()) d = d.copy(hostKeyFingerprint = r.fingerprint)
                                    ctx.getString(R.string.connected, r.entries)
                                },
                                { ctx.getString(R.string.failed, it.describe()) },
                            )
                        }
                    }
                }, icon = Icons.Filled.NetworkCheck)
            }
            TvButton(stringResource(R.string.cancel), onDone)
            if (!isNew) TvButton(stringResource(R.string.delete), { confirmDelete = true }, icon = Icons.Filled.Delete)
        }
    }

    if (showFolderFallback) LibraryFolderPicker(
        onPick = { path ->
            showFolderFallback = false
            d = d.copy(treeUri = "", path = path, name = d.name.ifBlank { path.trimEnd('/').substringAfterLast('/') })
        },
        onDismiss = { showFolderFallback = false },
    )

    if (confirmDelete) {
        // Start on Cancel so a double press of OK on the remote can't delete the source by accident.
        val cancelFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { cancelFocus.requestFocus() } }
        val name = initial.name.ifBlank { stringResource(R.string.this_source) }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_source_title)) },
            text = { Text(stringResource(R.string.delete_source_message, name)) },
            confirmButton = {
                TextButton({
                    confirmDelete = false
                    SourceStore.remove(d.id); Connections.invalidate(d.id); TrackCache.clear(d.id); onDone()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton({ confirmDelete = false }, Modifier.focusRequester(cancelFocus)) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (showPublicKey && d.publicKey.isNotBlank()) {
        val qr = remember(d.publicKey) { qrBitmap(d.publicKey.trim()).asImageBitmap() }
        AlertDialog(
            onDismissRequest = { showPublicKey = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.width(820.dp),
            confirmButton = { TextButton({ showPublicKey = false }) { Text(stringResource(R.string.done)) } },
            title = { Text(stringResource(R.string.add_public_key_title)) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(qr, stringResource(R.string.public_key_qr_desc), Modifier.size(260.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.add_public_key_help, d.username.ifBlank { stringResource(R.string.your_user) }))
                        Text(d.publicKey.trim(), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Start)
                    }
                }
            },
        )
    }
}

private fun validate(ctx: Context, d: Source): String? = when (d.type) {
    SourceType.SFTP -> when {
        d.host.isBlank() -> ctx.getString(R.string.host_required)
        d.username.isBlank() -> ctx.getString(R.string.username_required)
        d.auth == SftpAuth.KEY && d.privateKey.isBlank() -> ctx.getString(R.string.private_key_required)
        else -> null
    }
    SourceType.SMB -> when {
        d.host.isBlank() -> ctx.getString(R.string.server_required)
        d.share.isBlank() -> ctx.getString(R.string.share_required)
        else -> null
    }
    SourceType.FOLDER -> if (d.treeUri.isBlank() && d.path.isBlank()) ctx.getString(R.string.choose_folder_first) else null
    SourceType.LIBRARY -> null
}

/**
 * TV-friendly text setting: a focusable row showing the value. Pressing OK opens a dialog with the
 * keyboard, so D-padding through the form never pops the keyboard up uninvited.
 */
@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    multiLine: Boolean = false,
    type: KeyboardType = KeyboardType.Text,
) {
    var editing by remember { mutableStateOf(false) }
    TvCard({ editing = true }, modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            val shown = when {
                value.isEmpty() -> "—"
                secret -> "•".repeat(minOf(value.length, 12))
                multiLine -> value.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty() +
                    if (value.lines().size > 1) "  " + stringResource(R.string.lines_count, value.lines().size) else ""
                else -> value
            }
            Text(shown, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
    if (editing) {
        var text by remember { mutableStateOf(TextFieldValue(value, TextRange(0, value.length))) }
        val fr = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
        // TV keyboards make stray trailing spaces easy to add and impossible to see, so drop them.
        val commit = {
            onChange(if (multiLine) text.text.lines().joinToString("\n") { it.trimEnd() }.trimEnd() else text.text.trimEnd())
            editing = false
        }
        AlertDialog(
            onDismissRequest = { editing = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.width(720.dp),
            title = { Text(label) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(fr),
                    singleLine = !multiLine,
                    minLines = if (multiLine) 6 else 1,
                    maxLines = if (multiLine) 10 else 1,
                    textStyle = if (multiLine) MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    else MaterialTheme.typography.bodyLarge,
                    visualTransformation = if (secret && !multiLine) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (secret && !multiLine) KeyboardType.Password else type,
                        autoCorrectEnabled = false,
                        imeAction = if (multiLine) ImeAction.Default else ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { commit() }),
                )
            },
            confirmButton = { TextButton(commit) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton({ editing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * Whether some app can really handle [intent]. Android TV ships placeholder activities that claim the
 * file and folder picker intents but only show "You don't have an app that can do this", so they don't count.
 */
private fun hasRealHandler(ctx: Context, intent: Intent): Boolean =
    ctx.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        .any { it.activityInfo.packageName !in PICKER_STUBS }

private val PICKER_STUBS = setOf("com.android.tv.frameworkpackagestubs")
