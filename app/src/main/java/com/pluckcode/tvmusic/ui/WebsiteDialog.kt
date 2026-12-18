package com.pluckcode.tvmusic.ui

import com.pluckcode.tvmusic.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

const val WEBSITE = "https://pluckcode.com"

/**
 * A QR code for a PluckCode web page, to open on a phone (the TV has no browser to hand).
 * With [showVersion], also names the app, its version and the copyright (the About box). With [appIcon], the title
 * shows TV Music's icon instead of the PluckCode logo.
 */
@Composable
fun WebsiteDialog(onDismiss: () -> Unit, url: String = WEBSITE, title: String = "PluckCode", showVersion: Boolean = false, appIcon: Boolean = false) {
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
    val qr = remember(url) { qrBitmap(url).asImageBitmap() }
    val site = url.removePrefix("https://")
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.width(720.dp),
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.done)) } },
        title = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (appIcon) AppIcon(48) else Image(painterResource(R.drawable.pluckcode_logo), null, Modifier.size(48.dp))
                Text(title)
            }
        },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (showVersion) {
                        Text(stringResource(R.string.app_version, stringResource(R.string.app_name), version), style = MaterialTheme.typography.headlineSmall)
                        Text(stringResource(R.string.copyright), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(stringResource(R.string.website_scan, site), style = MaterialTheme.typography.titleMedium)
                }
                Image(qr, stringResource(R.string.qr_website_desc, site), Modifier.size(220.dp))
            }
        },
    )
}

/**
 * TV Music's launcher icon. It's an adaptive icon, which Compose can't draw directly, so this stacks its
 * two layers. Each layer is 108 units with the visible icon in the middle 72, hence the 1.5x size, clipped.
 */
@Composable
private fun AppIcon(sizeDp: Int) {
    Box(Modifier.size(sizeDp.dp).clip(RoundedCornerShape((sizeDp / 4).dp)), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize((sizeDp * 1.5f).dp))
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize((sizeDp * 1.5f).dp))
    }
}
