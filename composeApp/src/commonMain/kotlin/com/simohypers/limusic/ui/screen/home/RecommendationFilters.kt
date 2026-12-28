package com.simohypers.limusic.ui.screen.home

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simohypers.limusic.ui.component.SettingGroup
import com.simohypers.limusic.ui.component.SettingItem
import com.simohypers.limusic.viewModel.SettingsViewModel
import limusic.composeapp.generated.resources.Res
import limusic.composeapp.generated.resources.add
import limusic.composeapp.generated.resources.ai_licence_aislist
import limusic.composeapp.generated.resources.ai_licence_soundproof
import limusic.composeapp.generated.resources.block_artist
import limusic.composeapp.generated.resources.blocked_artists
import limusic.composeapp.generated.resources.blocked_artists_hint
import limusic.composeapp.generated.resources.cancel
import limusic.composeapp.generated.resources.filter_recommendations_hint
import limusic.composeapp.generated.resources.hide_ai
import limusic.composeapp.generated.resources.unblock
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RecommendationFilters(viewModel: SettingsViewModel) {
    val blocked by viewModel.blockedArtists.collectAsStateWithLifecycle()
    val enabled by viewModel.aiFilterOn.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    SettingGroup(title = stringResource(Res.string.blocked_artists)) {
        SettingItem(
            title = stringResource(Res.string.block_artist),
            subtitle = stringResource(Res.string.blocked_artists_hint),
            smallSubtitle = true,
            onClick = { adding = true },
        )
        blocked.forEach { artist ->
            SettingItem(
                title = artist.name,
                otherView = {
                    TextButton(onClick = { viewModel.unblockArtist(artist.key) }) {
                        Text(stringResource(Res.string.unblock))
                    }
                },
            )
        }
        SettingItem(
            title = stringResource(Res.string.hide_ai),
            subtitle = buildString {
                append(stringResource(Res.string.filter_recommendations_hint))
                if (enabled) {
                    appendLine()
                    appendLine(stringResource(Res.string.ai_licence_aislist))
                    append(stringResource(Res.string.ai_licence_soundproof))
                }
            },
            smallSubtitle = true,
            switch = enabled to viewModel::setAiFilter,
        )
    }
    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(Res.string.block_artist)) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    viewModel.blockByName(name)
                    adding = false
                }) { Text(stringResource(Res.string.add)) }
            },
            dismissButton = {
                TextButton(onClick = { adding = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
}
