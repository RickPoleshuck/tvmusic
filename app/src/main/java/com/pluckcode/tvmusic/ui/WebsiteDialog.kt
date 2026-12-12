package com.pluckcode.tvmusic.ui

import com.pluckcode.tvmusic.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

const val WEBSITE = "https://pluckcode.com"
const val PRIVACY_POLICY = "https://pluckcode.com/tvmusic/privacy"

/** A QR code for a PluckCode web page, to open on a phone (the TV has no browser to hand). */
@Composable
fun WebsiteDialog(onDismiss: () -> Unit, url: String = WEBSITE, title: String = "PluckCode") {
    val qr = remember(url) { qrBitmap(url).asImageBitmap() }
    val site = url.removePrefix("https://")
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.width(720.dp),
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.done)) } },
        title = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.pluckcode_logo), null, Modifier.size(48.dp))
                Text(title)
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
