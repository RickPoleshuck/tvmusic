package com.pluckcode.tvmusic.ui

import com.pluckcode.tvmusic.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * The privacy policy, readable on the TV itself. The text ships with the app in res/raw/privacy_policy.md
 * (Spanish in res/raw-es/), so Android picks the TV's language. Each paragraph takes focus in turn, so the
 * remote's up/down keys scroll through the text.
 */
@Composable
fun PrivacyDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val paragraphs = remember {
        ctx.resources.openRawResource(R.raw.privacy_policy).bufferedReader().use { parsePolicy(it.readText()) }
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.width(900.dp),
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.done)) } },
        title = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.pluckcode_logo), null, Modifier.size(40.dp))
                Text(stringResource(R.string.privacy_policy_title))
            }
        },
        text = {
            LazyColumn(Modifier.height(330.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(paragraphs) { i, p ->
                    Paragraph(p, if (i == 0) Modifier.focusRequester(first) else Modifier)
                }
            }
        },
    )
}

/**
 * Splits the policy file into paragraphs. Paragraphs are separated by blank lines; a line starting
 * with "# " is a heading and each line starting with "- " is a list item (shown with a bullet).
 */
private fun parsePolicy(text: String): List<String> =
    text.split(Regex("\\n\\s*\\n")).flatMap { block ->
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isNotEmpty() && lines.all { it.startsWith("- ") }) lines.map { "• " + it.removePrefix("- ") }
        else listOfNotNull(lines.joinToString(" ").ifEmpty { null })
    }

@Composable
private fun Paragraph(text: String, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    val heading = text.startsWith("# ")
    Text(
        text.removePrefix("# "),
        style = if (heading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
        color = if (heading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(if (focused) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = if (heading) 6.dp else 2.dp),
    )
}
