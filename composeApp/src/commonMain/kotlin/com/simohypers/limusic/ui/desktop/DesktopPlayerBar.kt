// SPDX-License-Identifier: GPL-3.0-only
package com.simohypers.limusic.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.simohypers.limusic.domain.data.player.GenericMediaItem
import com.simohypers.limusic.domain.mediaservice.handler.RepeatState
import com.simohypers.limusic.extension.formatDuration
import com.simohypers.limusic.ui.icon.AvTimer
import com.simohypers.limusic.ui.icon.Favorite
import com.simohypers.limusic.ui.icon.FavoriteBorder
import com.simohypers.limusic.ui.icon.Fullscreen
import com.simohypers.limusic.ui.icon.GraphicEq
import com.simohypers.limusic.ui.icon.Groups
import com.simohypers.limusic.ui.icon.LimusicIcons
import com.simohypers.limusic.ui.icon.Lyrics
import com.simohypers.limusic.ui.icon.MoreVert
import com.simohypers.limusic.ui.icon.Pause
import com.simohypers.limusic.ui.icon.PlayArrow
import com.simohypers.limusic.ui.icon.QueueMusic
import com.simohypers.limusic.ui.icon.Repeat
import com.simohypers.limusic.ui.icon.RepeatOne
import com.simohypers.limusic.ui.icon.Shuffle
import com.simohypers.limusic.ui.icon.SkipNext
import com.simohypers.limusic.ui.icon.SkipPrevious
import com.simohypers.limusic.ui.icon.VolumeDown
import com.simohypers.limusic.ui.icon.VolumeOff
import com.simohypers.limusic.ui.icon.VolumeUp
import com.simohypers.limusic.ui.theme.rounded
import com.simohypers.limusic.ui.theme.typo
import com.simohypers.limusic.viewModel.SharedViewModel
import com.simohypers.limusic.viewModel.UIEvent
import limusic.composeapp.generated.resources.Res
import limusic.composeapp.generated.resources.equalizer
import limusic.composeapp.generated.resources.like
import limusic.composeapp.generated.resources.lyrics
import limusic.composeapp.generated.resources.pause
import limusic.composeapp.generated.resources.play
import limusic.composeapp.generated.resources.queue
import limusic.composeapp.generated.resources.shuffle
import limusic.composeapp.generated.resources.sleep
import org.jetbrains.compose.resources.stringResource

/**
 * Full-width persistent bottom player bar matching SimoHypers/limusic:
 * left artwork/metadata/like, center transport + scrub bar, right panel chips + volume + theater + overflow.
 */
@Composable
fun DesktopPlayerBar(
    sharedViewModel: SharedViewModel,
    rightPanel: DesktopPanelTab?,
    compactWidth: Boolean,
    containerColor: Color,
    onTogglePanel: (DesktopPanelTab) -> Unit,
    onOpenFullscreen: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenListenTogether: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nowPlaying by sharedViewModel.nowPlayingState.collectAsStateWithLifecycle()
    val control by sharedViewModel.controllerState.collectAsStateWithLifecycle()
    val timeline by sharedViewModel.timeline.collectAsStateWithLifecycle()
    val sleepTimer by sharedViewModel.sleepTimerState.collectAsStateWithLifecycle()

    val hasTrack = nowPlaying?.mediaItem != null && nowPlaying?.mediaItem != GenericMediaItem.EMPTY
    val song = nowPlaying?.songEntity
    val artworkUrl = song?.thumbnails ?: nowPlaying?.mediaItem?.metadata?.artworkUri
    val title = song?.title ?: nowPlaying?.mediaItem?.metadata?.title.orEmpty()
    val artist = song?.artistName?.joinToString(", ") ?: nowPlaying?.mediaItem?.metadata?.artist.orEmpty()

    var draggingProgress by remember { mutableStateOf<Float?>(null) }
    val liveProgress =
        if (timeline.total > 0L && timeline.current >= 0L) {
            (timeline.current.toFloat() / timeline.total.toFloat() * 100f).coerceIn(0f, 100f)
        } else {
            0f
        }
    LaunchedEffect(timeline.current, timeline.total) {
        if (draggingProgress != null && timeline.total <= 0L) draggingProgress = null
    }
    val shownProgress = draggingProgress ?: liveProgress
    val shownPositionMs =
        if (draggingProgress != null && timeline.total > 0L) {
            (timeline.total * (draggingProgress ?: 0f) / 100f).toLong()
        } else {
            timeline.current.coerceAtLeast(0L)
        }

    var volumeBeforeMute by remember { mutableFloatStateOf(1f) }
    var menuOpen by remember { mutableStateOf(false) }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(containerColor)
                .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Row(
            modifier = Modifier.fillMaxWidth().height(80.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Left: Artwork, title, artist, like toggle.
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(52.dp)
                            .clip(rounded(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable(enabled = hasTrack) { onOpenFullscreen() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (!artworkUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = artworkUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(52.dp),
                        )
                    } else {
                        Icon(
                            imageVector = LimusicIcons.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).clickable(enabled = hasTrack) { onOpenFullscreen() },
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (hasTrack) title else "Nothing playing",
                        style = typo().bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (hasTrack) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (hasTrack && artist.isNotBlank()) {
                        Text(
                            text = artist,
                            style = typo().bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (hasTrack) {
                    IconButton(
                        onClick = { sharedViewModel.onUIEvent(UIEvent.ToggleLike) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = if (control.isLiked) LimusicIcons.Favorite else LimusicIcons.FavoriteBorder,
                            contentDescription = stringResource(Res.string.like),
                            tint = if (control.isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Center: Transport buttons + scrubbable seek bar.
            Column(
                modifier = Modifier.weight(1.4f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ModeIconButton(
                        icon = LimusicIcons.Shuffle,
                        contentDescription = stringResource(Res.string.shuffle),
                        active = control.isShuffle,
                        enabled = hasTrack,
                        onClick = { sharedViewModel.onUIEvent(UIEvent.Shuffle) },
                    )
                    IconButton(
                        onClick = { sharedViewModel.onUIEvent(UIEvent.Previous) },
                        enabled = hasTrack,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = LimusicIcons.SkipPrevious,
                            contentDescription = "Previous",
                            tint = if (hasTrack) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasTrack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                ).clickable(enabled = hasTrack) { sharedViewModel.onUIEvent(UIEvent.PlayPause) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (control.isPlaying) LimusicIcons.Pause else LimusicIcons.PlayArrow,
                            contentDescription = stringResource(if (control.isPlaying) Res.string.pause else Res.string.play),
                            tint = if (hasTrack) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = { sharedViewModel.onUIEvent(UIEvent.Next) },
                        enabled = hasTrack,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = LimusicIcons.SkipNext,
                            contentDescription = "Next",
                            tint = if (hasTrack) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    ModeIconButton(
                        icon = if (control.repeatState == RepeatState.One) LimusicIcons.RepeatOne else LimusicIcons.Repeat,
                        contentDescription = "Repeat",
                        active = control.repeatState != RepeatState.None,
                        enabled = hasTrack,
                        onClick = { sharedViewModel.onUIEvent(UIEvent.Repeat) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().height(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (hasTrack && !timeline.isLive) formatDuration(shownPositionMs) else "00:00",
                        style = typo().labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = shownProgress,
                        onValueChange = { if (hasTrack && timeline.total > 0L && !timeline.isLive) draggingProgress = it },
                        onValueChangeFinished = {
                            val target = draggingProgress
                            draggingProgress = null
                            if (target != null && hasTrack && timeline.total > 0L && !timeline.isLive) {
                                sharedViewModel.onUIEvent(UIEvent.UpdateProgress(target))
                            }
                        },
                        valueRange = 0f..100f,
                        enabled = hasTrack && timeline.total > 0L && !timeline.isLive,
                        colors =
                            SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                            ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text =
                            when {
                                !hasTrack -> "00:00"
                                timeline.isLive -> "LIVE"
                                else -> formatDuration(timeline.total.coerceAtLeast(0L))
                            },
                        style = typo().labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Right: Lyrics/Queue chips, volume, fullscreen theater, and overflow menu.
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                ModeIconButton(
                    icon = LimusicIcons.Lyrics,
                    contentDescription = stringResource(Res.string.lyrics),
                    active = rightPanel == DesktopPanelTab.Lyrics,
                    enabled = true,
                    onClick = { onTogglePanel(DesktopPanelTab.Lyrics) },
                )
                ModeIconButton(
                    icon = LimusicIcons.QueueMusic,
                    contentDescription = stringResource(Res.string.queue),
                    active = rightPanel == DesktopPanelTab.Queue,
                    enabled = true,
                    onClick = { onTogglePanel(DesktopPanelTab.Queue) },
                )

                if (!compactWidth) {
                    val vol = control.volume.coerceIn(0f, 1f)
                    IconButton(
                        onClick = {
                            if (vol > 0.01f) {
                                volumeBeforeMute = vol
                                sharedViewModel.onUIEvent(UIEvent.UpdateVolume(0f))
                            } else {
                                sharedViewModel.onUIEvent(UIEvent.UpdateVolume(volumeBeforeMute.coerceAtLeast(0.2f)))
                            }
                        },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector =
                                when {
                                    vol <= 0.01f -> LimusicIcons.VolumeOff
                                    vol < 0.5f -> LimusicIcons.VolumeDown
                                    else -> LimusicIcons.VolumeUp
                                },
                            contentDescription = "Volume",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Slider(
                        value = vol,
                        onValueChange = { sharedViewModel.onUIEvent(UIEvent.UpdateVolume(it)) },
                        valueRange = 0f..1f,
                        modifier = Modifier.width(88.dp),
                        colors =
                            SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                            ),
                    )
                }

                IconButton(
                    onClick = onOpenFullscreen,
                    enabled = hasTrack,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = LimusicIcons.Fullscreen,
                        contentDescription = "Fullscreen theater",
                        tint = if (hasTrack) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp),
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = LimusicIcons.MoreVert,
                            contentDescription = "More controls",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.equalizer)) },
                            leadingIcon = { Icon(LimusicIcons.GraphicEq, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onOpenSettings()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                val sleepLabel =
                                    if (sleepTimer.timeRemaining > 0) {
                                        "${stringResource(Res.string.sleep)} (${sleepTimer.timeRemaining}m) — Stop"
                                    } else {
                                        "${stringResource(Res.string.sleep)} (30m)"
                                    }
                                Text(sleepLabel)
                            },
                            leadingIcon = { Icon(LimusicIcons.AvTimer, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                if (sleepTimer.timeRemaining > 0) {
                                    sharedViewModel.stopSleepTimer()
                                } else {
                                    sharedViewModel.setSleepTimer(30)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Listen Together") },
                            leadingIcon = { Icon(LimusicIcons.Groups, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onOpenListenTogether()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier
                .size(width = 36.dp, height = 38.dp)
                .clip(rounded(8.dp))
                .clickable(enabled = enabled, onClick = onClick),
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint =
                when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    active -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.height(2.dp))
        Box(
            modifier =
                Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(if (active && enabled) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}
