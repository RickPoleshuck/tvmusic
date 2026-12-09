package com.pluckcode.tvmusic.ui

import com.pluckcode.tvmusic.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

private const val CONTACT_EMAIL = "info@pluckcode.com"
private const val WEBSITE = "https://pluckcode.com"

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val version = remember { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }
    val qr = remember { qrBitmap("mailto:$CONTACT_EMAIL?subject=TV%20Music").asImageBitmap() }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.width(720.dp),
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.done)) } },
        title = { Text(stringResource(R.string.about_title)) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.version, version.orEmpty()), style = MaterialTheme.typography.titleMedium)
                    Text("PluckCode LLC", style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.copyright))
                    Text(stringResource(R.string.about_feedback, CONTACT_EMAIL))
                }
                Image(qr, stringResource(R.string.qr_email_desc, CONTACT_EMAIL), Modifier.size(220.dp))
            }
        },
    )
}

/** A QR code for the PluckCode website, to open on a phone (the TV has no browser to hand). */
@Composable
fun WebsiteDialog(onDismiss: () -> Unit) {
    val qr = remember { qrBitmap(WEBSITE).asImageBitmap() }
    val site = WEBSITE.removePrefix("https://")
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.width(720.dp),
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.done)) } },
        title = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.pluckcode_logo), null, Modifier.size(48.dp))
                Text("PluckCode")
            }
        },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.website_scan, site), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Image(qr, stringResource(R.string.qr_website_desc, site), Modifier.size(220.dp))
            }
        },
    )
}
