package com.pluckcode.tvmusic.ui

import com.pluckcode.tvmusic.R
import androidx.compose.ui.res.stringResource
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.pluckcode.tvmusic.browse.cachedTracks
import com.pluckcode.tvmusic.browse.browserFor
import com.pluckcode.tvmusic.data.Source
import com.pluckcode.tvmusic.data.SourceStore
import com.pluckcode.tvmusic.data.SourceType
import com.pluckcode.tvmusic.data.TrackCache
import kotlin.coroutines.cancellation.CancellationException

fun SourceType.icon() = when (this) {
    SourceType.SFTP -> Icons.Filled.Terminal
    SourceType.SMB -> Icons.Filled.Lan
    SourceType.FOLDER -> Icons.Filled.Folder
    SourceType.LIBRARY -> Icons.Filled.LibraryMusic
}

@Composable
fun HomeScreen(player: Player?, hasMedia: Boolean, onOpen: (Source) -> Unit, onEdit: (Source) -> Unit, onPlaying: () -> Unit) {
    val ctx = LocalContext.current
    val saved by SourceStore.sources.collectAsState()
    val lastUsed by SourceStore.lastUsed.collectAsState()
    // Most recently opened first; never-opened ones keep their usual order after those.
    val sources = (listOf(Source.LIBRARY) + saved).sortedByDescending { lastUsed[it.id] ?: 0L }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column {
        // Drawn above the list so the menu button's focus label isn't hidden behind the first card.
        Row(Modifier.fillMaxWidth().zIndex(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
            // The way back to Now Playing after leaving it; only while something is loaded.
            if (hasMedia) {
                TvIconButton(Icons.Filled.MusicNote, stringResource(R.string.now_playing), onPlaying, label = stringResource(R.string.now_playing))
                Spacer(Modifier.width(12.dp))
            }
            ShuffleAllButton(stringResource(R.string.shuffle_all_music), player, onPlaying) { onFound ->
                // Walk every source in turn; one that is offline or unreadable is skipped rather than failing the rest.
                val items = mutableListOf<MediaItem>()
                var firstError: Exception? = null
                for (s in sources) {
                    val before = items.size
                    try {
                        cachedTracks(ctx, s) { onFound(before + it) }.mapTo(items) { it.toMediaItem(s.displayName) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (firstError == null) firstError = e
                    }
                }
                if (items.isEmpty()) firstError?.let { throw it }
                items
            }
            Spacer(Modifier.width(12.dp))
            TvIconButton(Icons.Filled.Refresh, stringResource(R.string.rescan_all_music), {
                TrackCache.clearAll()
                Toast.makeText(ctx, R.string.rescan_toast, Toast.LENGTH_SHORT).show()
            }, label = stringResource(R.string.rescan))
            Spacer(Modifier.width(12.dp))
            ConfigMenu(saved, onEdit)
        }
        Spacer(Modifier.height(20.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(sources, key = { _, s -> s.id }) { i, s ->
                TvCard(
                    onClick = { SourceStore.markUsed(s.id); onOpen(s) },
                    modifier = Modifier.fillMaxWidth().let { if (i == 0) it.focusRequester(first) else it },
                ) {
                    Icon(s.type.icon(), null, Modifier.size(32.dp))
                    Column(Modifier.padding(vertical = 2.dp)) {
                        Text(s.displayName, style = MaterialTheme.typography.titleLarge)
                        Text(s.subtitle, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item { Spacer(Modifier.fillMaxWidth().height(8.dp)) }
        }
    }
}

/** Hamburger menu holding source configuration: adding new sources and editing saved ones. */
@Composable
private fun ConfigMenu(saved: List<Source>, onEdit: (Source) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var showWebsite by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    val firstItem = remember { FocusRequester() }
    val pick: (Source) -> Unit = { open = false; onEdit(it) }

    Box {
        TvIconButton(Icons.Filled.Menu, stringResource(R.string.settings), { open = true })
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            LaunchedEffect(Unit) { runCatching { firstItem.requestFocus() } }
            Column(
                Modifier.width(320.dp).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TvButton(stringResource(R.string.add_sftp), { pick(Source(type = SourceType.SFTP, port = 22)) }, Modifier.fillMaxWidth().focusRequester(firstItem), icon = Icons.Filled.Add)
                TvButton(stringResource(R.string.add_smb), { pick(Source(type = SourceType.SMB, port = 445)) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
                TvButton(stringResource(R.string.add_folder), { pick(Source(type = SourceType.FOLDER)) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
                if (saved.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    saved.forEach { s ->
                        TvButton(stringResource(R.string.edit_source, s.displayName), { pick(s) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Edit)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                TvButton(stringResource(R.string.about), { open = false; showWebsite = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Info)
                TvButton(stringResource(R.string.privacy_policy), { open = false; showPrivacy = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.PrivacyTip)
            }
        }
    }
    if (showWebsite) WebsiteDialog(onDismiss = { showWebsite = false }, showVersion = true)
    if (showPrivacy) WebsiteDialog(onDismiss = { showPrivacy = false }, url = stringResource(R.string.privacy_policy_url), title = stringResource(R.string.privacy_policy_title), appIcon = true)
}
