package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.DesktopBuildInfo
import com.auramusic.desktop.data.EQUALIZER_BAND_COUNT
import com.auramusic.desktop.data.EQUALIZER_FREQUENCIES
import com.auramusic.desktop.data.DesktopStorage
import com.auramusic.desktop.data.normalizedBands
import com.auramusic.desktop.ui.theme.AppTheme

@Composable
fun SettingsScreen(appState: AppState, modifier: Modifier = Modifier) {
    val settings by appState.settings.collectAsState()
    val account  by appState.account.collectAsState()
    val busy     by appState.accountBusy.collectAsState()
    val error    by appState.accountError.collectAsState()

    var showAccountDialog by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var countryMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 24.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(24.dp))
        }

        // ── Account ───────────────────────────────────────────────────────────
        item { SectionHeader("Account", Icons.Filled.AccountCircle) }
        item {
            if (account.isSignedIn) {
                ListItem(
                    headlineContent = {
                        Text(account.name.ifBlank { "Signed in" }, style = MaterialTheme.typography.bodyLarge)
                    },
                    supportingContent = {
                        Text(
                            listOfNotNull(account.email.takeIf { it.isNotBlank() }, account.channelHandle.takeIf { it.isNotBlank() })
                                .joinToString(" • ")
                                .ifBlank { "Library and likes sync with YouTube Music" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { appState.refreshRemoteLibrary() }) {
                                Icon(Icons.Filled.Sync, "Refresh library")
                            }
                            TextButton(onClick = { appState.signOut() }) { Text("Sign out") }
                        }
                    },
                )
            } else {
                ListItem(
                    headlineContent = { Text("Sign in to YouTube Music", style = MaterialTheme.typography.bodyLarge) },
                    supportingContent = {
                        Text(
                            "Syncs liked songs, playlists, saved albums and artists, and unlocks the History tab.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    trailingContent = {
                        FilledTonalButton(onClick = { showAccountDialog = true }) { Text("Sign in") }
                    },
                )
            }
            if (busy) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Checking cookies with YouTube…", style = MaterialTheme.typography.bodySmall)
                }
            }
            error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }

        // ── Appearance ────────────────────────────────────────────────────────
        item {
            Spacer(Modifier.height(16.dp))
            SectionHeader("Appearance", Icons.Filled.Palette)
        }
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
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(
                    "UI scale: ${(settings.uiScale * 100).toInt()}%",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "Shrink the whole interface to fit smaller laptop screens",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value         = settings.uiScale,
                    onValueChange = { v -> appState.updateSettings { s -> s.copy(uiScale = v) } },
                    valueRange    = 0.8f..1.2f,
                    steps         = 7,
                    modifier      = Modifier.fillMaxWidth(),
                )
            }
        }

        // ── Playback ──────────────────────────────────────────────────────────
        item {
            Spacer(Modifier.height(16.dp))
            SectionHeader("Playback", Icons.Filled.Tune)
        }
        item {
            SettingsSwitch(
                title    = "Audio normalization",
                subtitle = "Loudness-normalise every track (mpv loudnorm)",
                checked  = settings.audioNormalize,
                onCheckedChange = {
                    appState.updateSettings { s -> s.copy(audioNormalize = it) }
                },
            )
        }
        item {
            SettingsSwitch(
                title    = "Skip silence",
                subtitle = "Trim silent gaps inside tracks",
                checked  = settings.skipSilence,
                onCheckedChange = {
                    appState.updateSettings { s -> s.copy(skipSilence = it) }
                },
            )
        }
        item {
            SettingsSwitch(
                title    = "SponsorBlock",
                subtitle = "Skip sponsor, self-promo and non-music segments in videos",
                checked  = settings.sponsorBlock,
                onCheckedChange = {
                    appState.updateSettings { s -> s.copy(sponsorBlock = it) }
                },
            )
        }
        item {
            SettingsSwitch(
                title    = "Autoplay radio",
                subtitle = "Keep the music going with YouTube's radio when the queue ends",
                checked  = settings.autoplayRadio,
                onCheckedChange = {
                    appState.updateSettings { s -> s.copy(autoplayRadio = it) }
                },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Equalizer", style = MaterialTheme.typography.bodyMedium) },
                supportingContent = {
                    Text(
                        if (settings.equalizerEnabled) "On — 10-band graphic EQ"
                        else "Off — 10-band graphic EQ",
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                trailingContent = {
                    TextButton(onClick = { showEqualizer = true }) { Text("Open") }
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

        // ── Discovery ─────────────────────────────────────────────────────────
        item {
            Spacer(Modifier.height(16.dp))
            SectionHeader("Discovery", Icons.Filled.Explore)
        }
        item {
            SettingsSwitch(
                title    = "Hide video songs",
                subtitle = "Exclude music videos from Explore, Charts and Top 100",
                checked  = settings.hideVideoSongs,
                onCheckedChange = {
                    appState.updateSettings { s -> s.copy(hideVideoSongs = it) }
                    appState.selectDiscoverTab(appState.discoverTab.value, force = true)
                },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Charts country", style = MaterialTheme.typography.bodyMedium) },
                supportingContent = { Text("Country used by the Top 100 tab", style = MaterialTheme.typography.bodySmall) },
                trailingContent = {
                    Box {
                        OutlinedButton(onClick = { countryMenu = true }) {
                            Text(settings.chartsCountry)
                        }
                        DropdownMenu(expanded = countryMenu, onDismissRequest = { countryMenu = false }) {
                            CHART_COUNTRIES.forEach { (code, name) ->
                                DropdownMenuItem(
                                    text = { Text("$name ($code)") },
                                    onClick = {
                                        appState.setChartsCountry(code)
                                        countryMenu = false
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }

        // ── Privacy ───────────────────────────────────────────────────────────
        item {
            Spacer(Modifier.height(16.dp))
            SectionHeader("Privacy", Icons.Filled.Lock)
        }
        item {
            ListItem(
                headlineContent = { Text("Clear listening history", style = MaterialTheme.typography.bodyMedium) },
                supportingContent = {
                    Text(
                        "Removes play counts and the personalised home rows. Likes and playlists are kept.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                trailingContent = {
                    TextButton(onClick = { showClearHistoryDialog = true }) { Text("Clear") }
                },
            )
        }

        // ── Storage ───────────────────────────────────────────────────────────
        item {
            Spacer(Modifier.height(16.dp))
            SectionHeader("Storage", Icons.Filled.Folder)
        }
        item { AboutRow("Data folder", DesktopStorage.directory.absolutePath) }
        item { AboutRow("Saved", "Settings, likes, playlists, queue and play history") }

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

    if (showAccountDialog) {
        AccountDialog(
            busy = busy,
            error = error,
            onDismiss = { showAccountDialog = false },
            onSignIn = { cookie -> appState.signIn(cookie) },
        )
    }

    if (showEqualizer) {
        EqualizerDialog(
            enabled = settings.equalizerEnabled,
            bands = settings.equalizerBands,
            onDismiss = { showEqualizer = false },
            onChange = { enabled, bands ->
                appState.updateSettings { it.copy(equalizerEnabled = enabled, equalizerBands = bands) }
            },
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear listening history?") },
            text = { Text("Your play counts and personalised home rows will be reset. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    appState.clearListeningHistory()
                    showClearHistoryDialog = false
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// ── Account dialog ────────────────────────────────────────────────────────────

@Composable
private fun AccountDialog(
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSignIn: (String) -> Unit,
) {
    var cookie by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Sign in with browser cookies") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Desktop has no Google sign-in window, so it reuses the session from your browser:",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "1. Open music.youtube.com in your browser and sign in.\n" +
                        "2. Open DevTools → Application → Cookies → https://music.youtube.com.\n" +
                        "3. Copy the full cookie header (or just the SAPISID / __Secure-3PSID values).\n" +
                        "4. Paste it below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = cookie,
                    onValueChange = { cookie = it },
                    label = { Text("Cookie header") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSignIn(cookie) },
                enabled = !busy && cookie.isNotBlank(),
            ) {
                Text(if (busy) "Signing in…" else "Sign in")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        },
    )
}

// ── Equalizer dialog ──────────────────────────────────────────────────────────

private val EQUALIZER_PRESETS: List<Pair<String, List<Float>>> = listOf(
    "Flat" to List(EQUALIZER_BAND_COUNT) { 0f },
    "Bass boost" to listOf(6f, 5f, 3.5f, 2f, 0.5f, 0f, 0f, 0f, 0f, 0f),
    "Vocal" to listOf(-2f, -1f, 0f, 2f, 3.5f, 3.5f, 2.5f, 1f, 0f, 0f),
    "Rock" to listOf(4f, 3f, 1.5f, -1f, -2f, -0.5f, 1.5f, 3f, 4f, 4.5f),
    "Electronic" to listOf(5f, 4f, 1f, 0f, -2f, 2f, 1f, 1f, 4f, 5f),
)

@Composable
private fun EqualizerDialog(
    enabled: Boolean,
    bands: List<Float>,
    onDismiss: () -> Unit,
    onChange: (Boolean, List<Float>) -> Unit,
) {
    var draft by remember { mutableStateOf(bands.normalizedBands()) }
    val currentEnabled = remember { mutableStateOf(enabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Equalizer", modifier = Modifier.weight(1f))
                Switch(
                    checked = currentEnabled.value,
                    onCheckedChange = {
                        currentEnabled.value = it
                        onChange(it, draft)
                    },
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EQUALIZER_PRESETS.forEach { (name, preset) ->
                        AssistChip(
                            onClick = {
                                draft = preset.normalizedBands()
                                onChange(currentEnabled.value, draft)
                            },
                            label = { Text(name, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                EQUALIZER_BAND_COUNT.let { count ->
                    repeat(count) { index ->
                        val gain = draft[index]
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                labelForFrequency(EQUALIZER_FREQUENCIES[index]),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(48.dp),
                            )
                            Slider(
                                value = gain,
                                onValueChange = { value ->
                                    draft = draft.toMutableList().also { it[index] = value }.normalizedBands()
                                    onChange(currentEnabled.value, draft)
                                },
                                valueRange = -12f..12f,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "${gain.toInt()} dB",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(48.dp),
                            )
                        }
                    }
                }
                Text(
                    "Applied live through mpv's audio filter chain.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private fun labelForFrequency(hz: Int): String =
    if (hz >= 1000) "${hz / 1000}k" else "$hz"

private val CHART_COUNTRIES = listOf(
    "US" to "United States",
    "GB" to "United Kingdom",
    "CA" to "Canada",
    "AU" to "Australia",
    "DE" to "Germany",
    "FR" to "France",
    "ES" to "Spain",
    "IT" to "Italy",
    "BR" to "Brazil",
    "MX" to "Mexico",
    "IN" to "India",
    "NG" to "Nigeria",
    "JP" to "Japan",
    "KR" to "South Korea",
)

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
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}
