package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.DesktopBuildInfo
import com.auramusic.desktop.data.EQUALIZER_BAND_COUNT
import com.auramusic.desktop.data.EQUALIZER_FREQUENCIES
import com.auramusic.desktop.data.DesktopStorage
import com.auramusic.desktop.data.normalizedBands
import com.auramusic.desktop.ui.theme.AppTheme

// ── Categories ────────────────────────────────────────────────────────────────

private enum class SettingsPage(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val group: String,
) {
    ACCOUNT(
        "Account",
        "YouTube Music sign-in and sync",
        Icons.Filled.AccountCircle,
        "General",
    ),
    APPEARANCE(
        "Appearance",
        "Theme, artwork colours and scale",
        Icons.Filled.Palette,
        "General",
    ),
    PLAYBACK(
        "Playback",
        "Sound, equalizer and queue",
        Icons.Filled.Headphones,
        "Listening",
    ),
    DISCOVERY(
        "Discovery",
        "Home feed and charts",
        Icons.Filled.Explore,
        "Listening",
    ),
    PRIVACY(
        "Privacy",
        "Listening history",
        Icons.Filled.Lock,
        "Data & app",
    ),
    STORAGE(
        "Storage",
        "Folders and saved data",
        Icons.Filled.Folder,
        "Data & app",
    ),
    ABOUT(
        "About",
        "Version and build details",
        Icons.Filled.Info,
        "Data & app",
    ),
}

private data class SettingEntry(
    val page: SettingsPage,
    val title: String,
    val subtitle: String,
)

private val ALL_SETTINGS = listOf(
    SettingEntry(SettingsPage.ACCOUNT, "Sign in to YouTube Music", "Sync likes, playlists, albums and artists"),
    SettingEntry(SettingsPage.ACCOUNT, "Refresh library", "Pull the latest likes and playlists from your account"),
    SettingEntry(SettingsPage.APPEARANCE, "Theme", "Dark, light or pure black"),
    SettingEntry(SettingsPage.APPEARANCE, "Artwork colours", "Tint the app with the colour of the playing cover"),
    SettingEntry(SettingsPage.APPEARANCE, "Interface scale", "Zoom the whole interface for small screens"),
    SettingEntry(SettingsPage.PLAYBACK, "Audio normalization", "Loudness-normalise every track"),
    SettingEntry(SettingsPage.PLAYBACK, "Skip silence", "Trim silent gaps inside tracks"),
    SettingEntry(SettingsPage.PLAYBACK, "SponsorBlock", "Skip sponsor and self-promo segments in videos"),
    SettingEntry(SettingsPage.PLAYBACK, "Autoplay radio", "Keep the music going when the queue ends"),
    SettingEntry(SettingsPage.PLAYBACK, "Equalizer", "10-band graphic EQ"),
    SettingEntry(SettingsPage.PLAYBACK, "Default volume", "Volume at the start of a session"),
    SettingEntry(SettingsPage.DISCOVERY, "Hide video songs", "Exclude music videos from Explore, Charts and Top 100"),
    SettingEntry(SettingsPage.DISCOVERY, "Charts country", "Country used by the Top 100 tab"),
    SettingEntry(SettingsPage.PRIVACY, "Clear listening history", "Removes play counts and personalised rows"),
    SettingEntry(SettingsPage.STORAGE, "Data folder", "Where settings and saved data live"),
    SettingEntry(SettingsPage.STORAGE, "Saved", "Settings, likes, playlists, queue and play history"),
    SettingEntry(SettingsPage.ABOUT, "Version", DesktopBuildInfo.VERSION_LABEL),
    SettingEntry(SettingsPage.ABOUT, "Platform", "Compose Desktop / JVM 21"),
    SettingEntry(SettingsPage.ABOUT, "Playback", "libmpv via JNA"),
    SettingEntry(SettingsPage.ABOUT, "Source", "YouTube Music (InnerTube)"),
    SettingEntry(SettingsPage.ABOUT, "License", "GPL-3.0"),
)

// ── Screen ────────────────────────────────────────────────────────────────────

@Composable
fun SettingsScreen(appState: AppState, modifier: Modifier = Modifier) {
    val settings by appState.settings.collectAsState()
    val account  by appState.account.collectAsState()
    val busy     by appState.accountBusy.collectAsState()
    val error    by appState.accountError.collectAsState()

    var page by remember { mutableStateOf(SettingsPage.ACCOUNT) }
    var query by remember { mutableStateOf("") }

    var showAccountDialog by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var countryMenu by remember { mutableStateOf(false) }

    Row(modifier = modifier.fillMaxSize()) {
        // ── Left pane: search and category list ───────────────────────────────
        Column(
            modifier = Modifier
                .width(300.dp)
                .fillMaxHeight()
                .padding(start = 22.dp, top = 22.dp, bottom = 12.dp),
        ) {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                placeholder = { Text("Find a setting") },
                leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Close, "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                ),
            )
            Spacer(Modifier.height(14.dp))

            if (query.isBlank()) {
                val groups = SettingsPage.entries.groupBy { it.group }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    groups.forEach { (group, pages) ->
                        item(key = "group-$group") {
                            Text(
                                text = group.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 2.dp),
                            )
                        }
                        items(pages, key = { it.name }) { item ->
                            SettingsNavItem(
                                page = item,
                                selected = page == item,
                                onClick = { page = item },
                            )
                        }
                    }
                }
            } else {
                val results = ALL_SETTINGS.filter {
                    it.title.contains(query, ignoreCase = true) ||
                        it.subtitle.contains(query, ignoreCase = true) ||
                        it.page.title.contains(query, ignoreCase = true)
                }
                if (results.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Filled.SearchOff,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "No settings match \"$query\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(end = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        items(results, key = { "${it.page.name}-${it.title}" }) { entry ->
                            SearchResultCard(
                                entry = entry,
                                onClick = {
                                    page = entry.page
                                    query = ""
                                },
                            )
                        }
                    }
                }
            }
        }

        // ── Right pane: selected category ─────────────────────────────────────
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 14.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header with icon tile.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 26.dp, vertical = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                page.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                page.title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                page.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 26.dp, end = 26.dp, bottom = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (page) {
                            SettingsPage.ACCOUNT -> AccountPage(
                                appState = appState,
                                signedIn = account.isSignedIn,
                                name = account.name,
                                email = account.email,
                                handle = account.channelHandle,
                                busy = busy,
                                error = error,
                                onSignInClick = { showAccountDialog = true },
                            )

                            SettingsPage.APPEARANCE -> AppearancePage(
                                appState = appState,
                                theme = settings.theme,
                                dynamicTheme = settings.dynamicTheme,
                                uiScale = settings.uiScale,
                            )

                            SettingsPage.PLAYBACK -> PlaybackPage(
                                appState = appState,
                                settings = settings,
                                onOpenEqualizer = { showEqualizer = true },
                            )

                            SettingsPage.DISCOVERY -> DiscoveryPage(
                                appState = appState,
                                hideVideoSongs = settings.hideVideoSongs,
                                chartsCountry = settings.chartsCountry,
                                countryMenuOpen = countryMenu,
                                onCountryMenuOpenChange = { countryMenu = it },
                            )

                            SettingsPage.PRIVACY -> PrivacyPage(
                                onClearClick = { showClearHistoryDialog = true },
                            )

                            SettingsPage.STORAGE -> StoragePage()

                            SettingsPage.ABOUT -> AboutPage()
                        }
                    }
                }
            }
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

// ── Left pane items ───────────────────────────────────────────────────────────

@Composable
private fun SettingsNavItem(
    page: SettingsPage,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg = when {
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        hovered  -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
        else     -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                page.icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary
                       else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                page.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                page.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary
                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SearchResultCard(entry: SettingEntry, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                entry.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${entry.page.title} · ${entry.subtitle}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ── Pages ─────────────────────────────────────────────────────────────────────

@Composable
private fun AccountPage(
    appState: AppState,
    signedIn: Boolean,
    name: String,
    email: String,
    handle: String,
    busy: Boolean,
    error: String?,
    onSignInClick: () -> Unit,
) {
    if (signedIn) {
        SettingCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        name.ifBlank { "Signed in" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            email.takeIf { it.isNotBlank() },
                            handle.takeIf { it.isNotBlank() },
                        ).joinToString(" · ").ifBlank { "Library and likes sync with YouTube Music" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalIconButton(
                    onClick = { appState.refreshRemoteLibrary() },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(Icons.Filled.Sync, "Refresh library", modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { appState.signOut() }) { Text("Sign out") }
            }
        }
    } else {
        SettingCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Sign in to YouTube Music",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Syncs liked songs, playlists, saved albums and artists, and unlocks the History tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                FilledTonalButton(onClick = onSignInClick, shape = CircleShape) {
                    Text("Sign in")
                }
            }
        }
    }
    if (busy) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun AppearancePage(
    appState: AppState,
    theme: AppTheme,
    dynamicTheme: Boolean,
    uiScale: Float,
) {
    val settings by appState.settings.collectAsState()
    SettingCard {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                "Theme",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Dark, light or pure black",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTheme.entries.forEach { option ->
                    val label = when (option) {
                        AppTheme.DARK   -> "Dark"
                        AppTheme.LIGHT  -> "Light"
                        AppTheme.BLACK  -> "Black"
                    }
                    FilterChip(
                        selected = theme == option,
                        onClick = { appState.updateSettings { it.copy(theme = option) } },
                        label = { Text(label) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }
    }
    SwitchCard(
        title = "Liquid Glass",
        subtitle = "Frosted-glass look on song boxes",
        checked = settings.liquidGlass,
        onCheckedChange = { appState.updateSettings { s -> s.copy(liquidGlass = it) } },
    )
    SwitchCard(
        title = "Artwork colours",
        subtitle = "Tint the app with the dominant colour of the playing cover art",
        checked = dynamicTheme,
        onCheckedChange = { value ->
            appState.updateSettings { it.copy(dynamicTheme = value) }
        },
    )
    SliderCard(
        title = "Interface scale",
        subtitle = "Shrink the whole interface to fit smaller laptop screens",
        valueText = "${(uiScale * 100).toInt()}%",
        value = uiScale,
        onValueChange = { value ->
            appState.updateSettings { it.copy(uiScale = value) }
        },
        valueRange = 0.8f..1.2f,
        steps = 7,
    )
}

@Composable
private fun PlaybackPage(
    appState: AppState,
    settings: com.auramusic.desktop.domain.AppSettings,
    onOpenEqualizer: () -> Unit,
) {
    SwitchCard(
        title = "Audio normalization",
        subtitle = "Loudness-normalise every track (mpv loudnorm)",
        checked = settings.audioNormalize,
        onCheckedChange = { appState.updateSettings { s -> s.copy(audioNormalize = it) } },
    )
    SwitchCard(
        title = "Skip silence",
        subtitle = "Trim silent gaps inside tracks",
        checked = settings.skipSilence,
        onCheckedChange = { appState.updateSettings { s -> s.copy(skipSilence = it) } },
    )
    SwitchCard(
        title = "SponsorBlock",
        subtitle = "Skip sponsor, self-promo and non-music segments in videos",
        checked = settings.sponsorBlock,
        onCheckedChange = { appState.updateSettings { s -> s.copy(sponsorBlock = it) } },
    )
    SwitchCard(
        title = "Autoplay radio",
        subtitle = "Keep the music going with YouTube's radio when the queue ends",
        checked = settings.autoplayRadio,
        onCheckedChange = { appState.updateSettings { s -> s.copy(autoplayRadio = it) } },
    )
    SettingCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Equalizer",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (settings.equalizerEnabled) "On — 10-band graphic EQ"
                    else "Off — 10-band graphic EQ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = onOpenEqualizer, shape = CircleShape) {
                Text("Open")
            }
        }
    }
    SliderCard(
        title = "Default volume",
        subtitle = "Volume at the start of a session",
        valueText = "${settings.defaultVolume}%",
        value = settings.defaultVolume / 100f,
        onValueChange = { value ->
            val vol = (value * 100).toInt()
            appState.updateSettings { s -> s.copy(defaultVolume = vol) }
            appState.player.setVolume(vol)
        },
    )
}

@Composable
private fun DiscoveryPage(
    appState: AppState,
    hideVideoSongs: Boolean,
    chartsCountry: String,
    countryMenuOpen: Boolean,
    onCountryMenuOpenChange: (Boolean) -> Unit,
) {
    SwitchCard(
        title = "Hide video songs",
        subtitle = "Exclude music videos from Explore, Charts and Top 100",
        checked = hideVideoSongs,
        onCheckedChange = { value ->
            appState.updateSettings { s -> s.copy(hideVideoSongs = value) }
            appState.selectDiscoverTab(appState.discoverTab.value, force = true)
        },
    )
    SettingCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Charts country",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "Country used by the Top 100 tab",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                OutlinedButton(
                    onClick = { onCountryMenuOpenChange(true) },
                    shape = CircleShape,
                ) {
                    Text(chartsCountry)
                }
                DropdownMenu(
                    expanded = countryMenuOpen,
                    onDismissRequest = { onCountryMenuOpenChange(false) },
                ) {
                    CHART_COUNTRIES.forEach { (code, countryName) ->
                        DropdownMenuItem(
                            text = { Text("$countryName ($code)") },
                            onClick = {
                                appState.setChartsCountry(code)
                                onCountryMenuOpenChange(false)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyPage(onClearClick: () -> Unit) {
    SettingCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Clear listening history",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "Removes play counts and the personalised home rows. Likes and playlists are kept.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            OutlinedButton(onClick = onClearClick, shape = CircleShape) {
                Text("Clear")
            }
        }
    }
}

@Composable
private fun StoragePage() {
    InfoCard("Data folder", DesktopStorage.directory.absolutePath)
    InfoCard("Saved", "Settings, likes, playlists, queue and play history")
}

@Composable
private fun AboutPage() {
    InfoCard("Version", DesktopBuildInfo.VERSION_LABEL)
    InfoCard("Platform", "Compose Desktop / JVM 21")
    InfoCard("Playback", "libmpv via JNA")
    InfoCard("Source", "YouTube Music (InnerTube)")
    InfoCard("License", "GPL-3.0")
    Text(
        "AuraMusic Desktop is not affiliated with YouTube or Google LLC.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

// ── Card helpers ──────────────────────────────────────────────────────────────

@Composable
private fun SettingCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(content = content)
    }
}

@Composable
private fun SwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun SliderCard(
    title: String,
    subtitle: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
) {
    SettingCard {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                ) {
                    Text(
                        valueText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun InfoCard(label: String, value: String) {
    SettingCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(16.dp))
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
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
