// SPDX-License-Identifier: GPL-3.0-only
package com.simohypers.limusic.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.simohypers.limusic.domain.mediaservice.handler.MediaPlayerHandler
import com.simohypers.limusic.ui.icon.Close
import com.simohypers.limusic.ui.icon.LimusicIcons
import com.simohypers.limusic.ui.icon.QueueMusic
import com.simohypers.limusic.ui.theme.rounded
import com.simohypers.limusic.ui.theme.typo
import com.simohypers.limusic.viewModel.SharedViewModel
import com.simohypers.limusic.viewModel.UIEvent
import limusic.composeapp.generated.resources.Res
import limusic.composeapp.generated.resources.lyrics
import limusic.composeapp.generated.resources.queue
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

enum class DesktopPanelTab { Queue, Lyrics }

/**
 * Togglable right-hand desktop panel showing either the live Queue or synced Lyrics.
 */
@Composable
fun DesktopSidePanel(
    tab: DesktopPanelTab,
    onSelectTab: (DesktopPanelTab) -> Unit,
    onClose: () -> Unit,
    sharedViewModel: SharedViewModel,
    mediaPlayerHandler: MediaPlayerHandler = koinInject(),
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxHeight()
                .clip(rounded(12.dp))
                .background(containerColor)
                .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier =
                    Modifier
                        .clip(rounded(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f))
                        .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                PanelSegment(
                    label = stringResource(Res.string.lyrics),
                    selected = tab == DesktopPanelTab.Lyrics,
                    onClick = { onSelectTab(DesktopPanelTab.Lyrics) },
                )
                PanelSegment(
                    label = stringResource(Res.string.queue),
                    selected = tab == DesktopPanelTab.Queue,
                    onClick = { onSelectTab(DesktopPanelTab.Queue) },
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = LimusicIcons.Close,
                    contentDescription = "Close panel",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        when (tab) {
            DesktopPanelTab.Queue -> DesktopQueueTab(sharedViewModel, mediaPlayerHandler)
            DesktopPanelTab.Lyrics -> DesktopLyricsTab(sharedViewModel)
        }
    }
}

@Composable
private fun PanelSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .clip(rounded(8.dp))
                .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = typo().labelMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun DesktopQueueTab(
    sharedViewModel: SharedViewModel,
    mediaPlayerHandler: MediaPlayerHandler,
) {
    val queueData by sharedViewModel.getQueueDataState().collectAsStateWithLifecycle()
    val nowPlaying by sharedViewModel.nowPlayingState.collectAsStateWithLifecycle()
    val tracks = queueData?.data?.listTracks.orEmpty()
    val activeVideoId = nowPlaying?.track?.videoId
    val currentIndex = remember(tracks, activeVideoId) {
        val orderIdx = mediaPlayerHandler.currentOrderIndex()
        if (orderIdx in tracks.indices && tracks[orderIdx].videoId == activeVideoId) orderIdx
        else tracks.indexOfFirst { it.videoId == activeVideoId }
    }

    if (tracks.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "Queue is empty",
                style = typo().bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) listState.animateScrollToItem((currentIndex - 2).coerceAtLeast(0))
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itemsIndexed(tracks, key = { idx, t -> "${idx}_${t.videoId}" }) { index, track ->
            val isCurrent = index == currentIndex
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(rounded(8.dp))
                        .background(if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { mediaPlayerHandler.playMediaItemInMediaSource(index) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clip(rounded(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    val art = track.thumbnails?.lastOrNull()?.url
                    if (!art.isNullOrBlank()) {
                        AsyncImage(
                            model = art,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp),
                        )
                    } else {
                        Icon(
                            imageVector = LimusicIcons.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = typo().bodyMedium.copy(fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = track.artists?.joinToString(", ") { it.name }.orEmpty()
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = typo().bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!track.duration.isNullOrBlank()) {
                    Text(
                        text = track.duration.orEmpty(),
                        style = typo().labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopLyricsTab(sharedViewModel: SharedViewModel) {
    val screenData by sharedViewModel.nowPlayingScreenData.collectAsStateWithLifecycle()
    val timeline by sharedViewModel.timeline.collectAsStateWithLifecycle()
    val lyricsData = screenData.lyricsData
    val lines = lyricsData?.lyrics?.lines.orEmpty()
    val isSynced =
        lyricsData?.lyrics?.syncType == "LINE_SYNCED" ||
            lyricsData?.lyrics?.syncType == "RICH_SYNCED" ||
            lines.any { (it.startTimeMs.toLongOrNull() ?: 0L) > 0L }
    val offsetMs = lyricsData?.offsetMs?.toLong() ?: 0L
    val activeIndex by remember(lines, isSynced, offsetMs) {
        derivedStateOf {
            if (!isSynced || lines.isEmpty()) -1
            else {
                val pos = timeline.current - offsetMs
                lines.indexOfLast { (it.startTimeMs.toLongOrNull() ?: 0L) <= pos }
            }
        }
    }

    if (lines.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "No lyrics available",
                style = typo().bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 3).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(lines, key = { idx, line -> "${idx}_${line.startTimeMs}" }) { index, line ->
            val startMs = line.startTimeMs.toLongOrNull()
            val active = index == activeIndex
            val past = activeIndex >= 0 && index < activeIndex
            Text(
                text = line.words.ifBlank { "♪" },
                style =
                    typo().titleMedium.copy(
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                color =
                    when {
                        active -> MaterialTheme.colorScheme.primary
                        past -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
                    },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(rounded(8.dp))
                        .clickable(enabled = isSynced && startMs != null && timeline.total > 0L && !timeline.isLive) {
                            val total = timeline.total
                            if (startMs != null && total > 0L) {
                                sharedViewModel.onUIEvent(
                                    UIEvent.UpdateProgress(((startMs + offsetMs).toFloat() / total.toFloat() * 100f).coerceIn(0f, 100f)),
                                )
                            }
                        }.padding(vertical = 4.dp, horizontal = 6.dp),
            )
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
