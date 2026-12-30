// SPDX-License-Identifier: GPL-3.0-only
package com.simohypers.limusic.ui.desktop

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.simohypers.limusic.domain.data.entities.LocalPlaylistEntity
import com.simohypers.limusic.ui.component.BottomNavScreen
import com.simohypers.limusic.ui.icon.ArrowBackIosNew
import com.simohypers.limusic.ui.icon.ArrowForwardIos
import com.simohypers.limusic.ui.icon.DownloadForOffline
import com.simohypers.limusic.ui.icon.LimusicIcons
import com.simohypers.limusic.ui.icon.QueueMusic
import com.simohypers.limusic.ui.icon.Settings
import com.simohypers.limusic.ui.theme.rounded
import com.simohypers.limusic.ui.theme.typo
import limusic.composeapp.generated.resources.Res
import limusic.composeapp.generated.resources.mono
import limusic.composeapp.generated.resources.playlists
import limusic.composeapp.generated.resources.settings
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Collapsible desktop sidebar matching SimoHypers/limusic:
 * 240dp expanded in landscape (with playlists), 64dp icon rail when collapsed.
 */
@Composable
fun DesktopSidebar(
    tabs: List<BottomNavScreen>,
    selectedIndex: Int,
    expanded: Boolean,
    inSettings: Boolean,
    activePlaylistId: Long?,
    playlists: List<LocalPlaylistEntity>,
    containerColor: Color,
    onToggleExpanded: () -> Unit,
    onTabClick: (Int) -> Unit,
    onOpenFiles: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    onOpenPlaylist: (LocalPlaylistEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val width by animateDpAsState(targetValue = if (expanded) 240.dp else 64.dp)

    Column(
        modifier =
            modifier
                .fillMaxHeight()
                .width(width)
                .background(containerColor)
                .statusBarsPadding()
                .padding(horizontal = if (expanded) 10.dp else 8.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = if (expanded) 6.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (expanded) Arrangement.SpaceBetween else Arrangement.Center,
        ) {
            if (expanded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(Res.drawable.mono),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp).clip(CircleShape),
                    )
                    Text(
                        text = "Limusic",
                        style = typo().titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onToggleExpanded,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = if (expanded) LimusicIcons.ArrowBackIosNew else LimusicIcons.ArrowForwardIos,
                    contentDescription = if (expanded) "Collapse sidebar" else "Expand sidebar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        tabs.forEachIndexed { index, tab ->
            SidebarNavRow(
                icon = tab.icon,
                label = stringResource(tab.title),
                selected = !inSettings && index == selectedIndex,
                expanded = expanded,
                onClick = { onTabClick(index) },
            )
        }

        if (onOpenFiles != null) {
            SidebarNavRow(
                icon = LimusicIcons.DownloadForOffline,
                label = "Files",
                selected = false,
                expanded = expanded,
                onClick = onOpenFiles,
            )
        }

        SidebarNavRow(
            icon = LimusicIcons.Settings,
            label = stringResource(Res.string.settings),
            selected = inSettings,
            expanded = expanded,
            onClick = onOpenSettings,
        )

        if (expanded && playlists.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(Res.string.playlists).uppercase(),
                style = typo().labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(playlists, key = { it.id }) { playlist ->
                    val active = activePlaylistId == playlist.id
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(rounded(10.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                                ).clickable { onOpenPlaylist(playlist) }
                                .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(28.dp)
                                    .clip(rounded(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!playlist.thumbnail.isNullOrBlank()) {
                                AsyncImage(
                                    model = playlist.thumbnail,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(28.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = LimusicIcons.QueueMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            text = playlist.title,
                            style = typo().bodyMedium.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SidebarNavRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val activeBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(rounded(10.dp))
                .background(if (selected) activeBg else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(horizontal = if (expanded) 12.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded) Arrangement.spacedBy(12.dp) else Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (expanded) null else label,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        if (expanded) {
            Text(
                text = label,
                style = typo().bodyMedium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
