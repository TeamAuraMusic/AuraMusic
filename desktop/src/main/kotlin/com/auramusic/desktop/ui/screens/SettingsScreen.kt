package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.DesktopBuildInfo
import com.auramusic.desktop.ui.theme.AppTheme

@Composable
fun SettingsScreen(appState: AppState, modifier: Modifier = Modifier) {
    val settings by appState.settings.collectAsState()

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 24.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(24.dp))
        }

        // ── Appearance ────────────────────────────────────────────────────────
        item { SectionHeader("Appearance", Icons.Filled.Palette) }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(
                    "Theme",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = settings.theme == theme,
                            onClick  = { appState.updateSettings { it.copy(theme = theme) } },
                            label    = {
                                Text(theme.name.lowercase()
                                    .replaceFirstChar { c -> c.uppercase() })
                            },
                        )
                    }
                }
            }
        }

        item {
            SettingsSwitch(
                title    = "Dynamic theme",
                subtitle = "Tint the app with the colours of the playing cover art",
                checked  = settings.dynamicTheme,
                onCheckedChange = {
                    appState.updateSettings { s -> s.copy(dynamicTheme = it) }
                },
            )
        }

        // ── Audio ─────────────────────────────────────────────────────────────
        item {
            Spacer(Modifier.height(16.dp))
            SectionHeader("Audio", Icons.Filled.Tune)
        }
        item {
            SettingsSwitch(
                title    = "Audio normalization",
                subtitle = "Adjust volume to a consistent level across tracks",
                checked  = settings.audioNormalize,
                onCheckedChange = {
                    appState.updateSettings { s -> s.copy(audioNormalize = it) }
                },
            )
        }
        item {
            SettingsSwitch(
                title    = "Skip silence",
                subtitle = "Skip silent gaps inside tracks",
                checked  = settings.skipSilence,
                onCheckedChange = {
                    appState.updateSettings { s -> s.copy(skipSilence = it) }
                },
            )
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(
                    "Default volume: ${settings.defaultVolume}%",
                    style = MaterialTheme.typography.titleSmall,
                )
                Slider(
                    value          = settings.defaultVolume / 100f,
                    onValueChange  = { v ->
                        val vol = (v * 100).toInt()
                        appState.updateSettings { s -> s.copy(defaultVolume = vol) }
                        appState.player.setVolume(vol)
                    },
                    modifier       = Modifier.fillMaxWidth(),
                )
            }
        }

        // ── About ─────────────────────────────────────────────────────────────
        item {
            Spacer(Modifier.height(16.dp))
            SectionHeader("About", Icons.Filled.Info)
        }
        item { AboutRow("Version",   DesktopBuildInfo.VERSION_LABEL) }
        item { AboutRow("Platform",  "Compose Desktop / JVM 21") }
        item { AboutRow("Playback",  "libmpv via JNA") }
        item { AboutRow("Source",    "YouTube Music (InnerTube)") }
        item { AboutRow("License",   "GPL-3.0") }
        item {
            Spacer(Modifier.height(12.dp))
            Text(
                "AuraMusic Desktop is not affiliated with YouTube or Google LLC.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ── Private helpers ───────────────────────────────────────────────────────────

@Composable
private fun SectionHeader(title: String, icon: ImageVector) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
        }
        HorizontalDivider()
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SettingsSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent   = { Text(title,    style = MaterialTheme.typography.bodyMedium) },
        supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodySmall) },
        trailingContent   = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        },
    )
}

@Composable
private fun AboutRow(label: String, value: String) {
    ListItem(
        headlineContent = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        trailingContent = {
            Text(value, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
    )
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}
