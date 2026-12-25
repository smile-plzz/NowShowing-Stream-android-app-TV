package com.nowshowing.tv.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.nowshowing.tv.BuildConfig
import com.nowshowing.tv.R
import com.nowshowing.tv.data.repository.MetadataHealth
import com.nowshowing.tv.ui.common.CardShape
import com.nowshowing.tv.ui.common.NsActionButton
import com.nowshowing.tv.ui.common.TvSectionTab
import com.nowshowing.tv.ui.common.focusSurface
import com.nowshowing.tv.ui.theme.*
import kotlinx.coroutines.launch

private enum class SettingsSection(val label: String, val description: String) {
    PLAYBACK("Playback", "Playback behavior, episode advancement, and pointer speed."),
    LIBRARY("Library & Data", "Backup, restore, cache clearing, and local data reset."),
    PRIVACY("Privacy & Metadata", "OMDb API keys and ad-blocking filter protection."),
    ABOUT("About & Support", "App health diagnostics, remote help, updates, and repository.")
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onNavigate: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateFeedback by remember { mutableStateOf<String?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<GitHubRelease?>(null) }

    var sectionName by rememberSaveable {
        mutableStateOf(if (MetadataHealth.failure.value != null) SettingsSection.PRIVACY.name else SettingsSection.PLAYBACK.name)
    }
    val section = SettingsSection.valueOf(sectionName)

    var metadataKey by remember { mutableStateOf("") }
    var testKeyFeedback by remember { mutableStateOf<String?>(null) }
    var isTestingKey by remember { mutableStateOf(false) }

    var showExportDialog by remember { mutableStateOf(false) }
    var exportedBackupJson by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }

    var reportMessage by remember { mutableStateOf("") }
    var showReport by remember { mutableStateOf(false) }
    var photoReport by remember { mutableStateOf<HealthReport?>(null) }
    var tipsReset by remember { mutableStateOf(false) }

    val entryFocus = remember { FocusRequester() }
    val reportFocus = remember { FocusRequester() }
    var restoreReportFocus by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { withFrameNanos { }; entryFocus.requestFocus() }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var live by remember { mutableStateOf("Live readings unavailable") }
    val recording by com.nowshowing.tv.diagnostics.BrowsingRecorder.recording.collectAsStateWithLifecycle()

    LaunchedEffect(section, lifecycleOwner, showReport) {
        if (section == SettingsSection.ABOUT && !showReport) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                while (true) { live = liveMemory(context); kotlinx.coroutines.delay(2000) }
            }
        }
    }
    LaunchedEffect(restoreReportFocus) {
        if (restoreReportFocus) { withFrameNanos { }; reportFocus.requestFocus(); restoreReportFocus = false }
    }

    if (showReport) photoReport?.let { HealthPhotoDialog(it) { showReport = false; restoreReportFocus = true } }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(stringResource(R.string.settings_library_backup_json), color = NsTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_your_library_data_has_been), color = NsTextSecondary, fontSize = 16.sp)
                    Text("Characters: ${exportedBackupJson.length}", color = NsTextTertiary, fontSize = 16.sp)
                }
            },
            confirmButton = {
                NsActionButton(stringResource(R.string.settings_done), null) { showExportDialog = false }
            }
        )
    }

    if (showImportDialog) {
        val pasteFocus = remember { FocusRequester() }
        val importFocus = remember { FocusRequester() }
        var importError by remember { mutableStateOf<String?>(null) }
        var pastes by remember { mutableIntStateOf(0) }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(stringResource(R.string.settings_restore_library_from_json), color = NsTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.settings_paste_or_enter_a_valid), color = NsTextSecondary, fontSize = 16.sp)
                    OutlinedTextField(
                        value = importJsonText,
                        onValueChange = { importJsonText = it },
                        modifier = Modifier.fillMaxWidth().height(140.dp),
                        label = { Text(stringResource(R.string.settings_backup_json)) },
                        placeholder = { Text("{\"version\":1,\"watchlist\":[...],\"watchedEpisodes\":[...]}") }
                    )
                    importError?.let { Text(it, color = NsDestructive, fontSize = 16.sp) }
                }
            },
            confirmButton = {
                // Starting on the text field would open the keyboard over the buttons.
                LaunchedEffect(pastes) {
                    withFrameNanos { }
                    runCatching { (if (pastes == 0) pasteFocus else importFocus).requestFocus() }
                }
                NsActionButton(stringResource(R.string.settings_paste), null, modifier = Modifier.focusRequester(pasteFocus)) {
                    importError = null
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    importJsonText = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    if (importJsonText.isBlank()) importError = context.getString(R.string.settings_clipboard_empty) else pastes++
                }
                NsActionButton(stringResource(R.string.settings_import), null,
                    modifier = Modifier.focusRequester(importFocus), enabled = importJsonText.isNotBlank()) {
                    viewModel.importLibrary(importJsonText) { success, message ->
                        if (success) {
                            showImportDialog = false
                            importJsonText = ""
                        } else importError = message
                    }
                }
            },
            dismissButton = {
                NsActionButton(stringResource(R.string.servers_cancel), null) { showImportDialog = false }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.settings_reset_application_data), color = NsDestructive, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.settings_this_will_clear_your_browsing),
                        color = NsTextPrimary,
                        fontSize = 16.sp
                    )
                    Text(
                        stringResource(R.string.settings_choose_whether_you_would_like),
                        color = NsTextSecondary,
                        fontSize = 16.sp
                    )
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NsActionButton(stringResource(R.string.settings_reset_keep_watchlist), null) {
                        viewModel.resetAppData(keepWatchlist = true) {
                            showResetDialog = false
                        }
                    }
                    NsActionButton(stringResource(R.string.settings_wipe_all_include_watchlist), null) {
                        viewModel.resetAppData(keepWatchlist = false) {
                            showResetDialog = false
                        }
                    }
                    NsActionButton(stringResource(R.string.servers_cancel), null) { showResetDialog = false }
                }
            }
        )
    }

    if (showUpdateDialog) {
        availableRelease?.let { release ->
            AlertDialog(
                onDismissRequest = { showUpdateDialog = false },
                title = { Text("Update available: ${release.tagName}", color = NsTextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = release.name ?: release.tagName,
                            fontWeight = FontWeight.Bold,
                            color = NsAccent
                        )
                        val notes = release.body?.take(300)?.trim().orEmpty()
                        if (notes.isNotBlank()) {
                            Text(
                                text = if (notes.length >= 300) "$notes…" else notes,
                                color = NsTextSecondary,
                                fontSize = 16.sp
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_visit_the_github_release_page),
                            color = NsTextTertiary,
                            fontSize = 16.sp
                        )
                    }
                },
                confirmButton = {
                    NsActionButton(stringResource(R.string.settings_open_release_page), null) {
                        showUpdateDialog = false
                        runCatching {
                            val url = release.htmlUrl.ifBlank { "https://github.com/${BuildConfig.REPO_SLUG}/releases" }
                            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                        }
                    }
                },
                dismissButton = {
                    NsActionButton(stringResource(R.string.settings_dismiss), null) { showUpdateDialog = false }
                }
            )
        }
    }

    Column(Modifier.fillMaxSize().background(NsBackground)) {
        Row(Modifier.fillMaxWidth().padding(start = NsSpacing.pageMargin, end = NsSpacing.pageMargin, top = NsSpacing.safeMarginVertical, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.settings_settings), color = NsTextPrimary, style = NsTypography.Title, fontWeight = FontWeight.Bold)
            Text("${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}", color = NsTextSecondary, style = NsTypography.Caption)
        }
        // Coming up from the page lands on the open section, not on the first one.
        @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
        LazyRow(Modifier.focusProperties { enter = { entryFocus } },
            contentPadding = PaddingValues(horizontal = NsSpacing.pageMargin, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(SettingsSection.entries, key = { it.name }) { tab ->
                TvSectionTab(tab.label, tab == section,
                    modifier = if (tab == section) Modifier.focusRequester(entryFocus) else Modifier) { sectionName = tab.name }
            }
        }
        key(section) {
            val scroll = rememberLazyListState()
            LazyColumn(state = scroll, modifier = Modifier.weight(1f).testTag("settings-column"),
                contentPadding = PaddingValues(horizontal = NsSpacing.pageMargin, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item(key = "intro") { Text(section.description, color = NsTextSecondary, fontSize = 16.sp) }

                when (section) {
                    // =========================================================================
                    // 1. PLAYBACK GROUP
                    // =========================================================================
                    SettingsSection.PLAYBACK -> {
                        item(key = "autoplay") {
                            SettingToggleItem(
                                stringResource(R.string.settings_autoplay_next_episode),
                                stringResource(R.string.settings_continue_automatically_when_the_source),
                                state.autoplay,
                                viewModel::toggleAutoplay
                            )
                        }
                        item(key = "library_servers") { LibraryServersCard() }
                        item(key = "library_auto_switch") {
                            val servers = remember { com.nowshowing.tv.library.LibraryServerStore(context) }
                            var autoSwitch by remember { mutableStateOf(servers.autoSwitch) }
                            SettingToggleItem(
                                stringResource(R.string.servers_auto_title),
                                stringResource(R.string.servers_auto_body),
                                autoSwitch
                            ) { servers.autoSwitch = !autoSwitch; autoSwitch = !autoSwitch }
                        }
                        item(key = "home_shelves") {
                            val shelfPrefs = remember { com.nowshowing.tv.ui.home.HomeShelfPrefs(context) }
                            var hiddenShelves by remember { mutableStateOf(shelfPrefs.hidden()) }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(stringResource(R.string.settings_home_shelves), color = NsTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                var order by remember { mutableStateOf(shelfPrefs.order()) }
                                val labels = com.nowshowing.tv.ui.home.HomeShelves.options().associate { it.id to it.label }
                                order.forEach { id ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(Modifier.weight(1f)) {
                                            SettingToggleItem(
                                                labels[id].orEmpty(),
                                                stringResource(R.string.settings_show_this_shelf_on_home),
                                                id !in hiddenShelves
                                            ) { hiddenShelves = shelfPrefs.toggle(id) }
                                        }
                                        NsActionButton(stringResource(R.string.settings_up), null, enabled = id != order.first()) { order = shelfPrefs.move(id, -1) }
                                        NsActionButton(stringResource(R.string.settings_down), null, enabled = id != order.last()) { order = shelfPrefs.move(id, 1) }
                                    }
                                }
                            }
                        }
                        item(key = "pointer_speed") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(NsShape.cardRadius))
                                    .background(NsSurface1)
                                    .border(1.dp, NsSeparator, RoundedCornerShape(NsShape.cardRadius))
                                    .padding(20.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(stringResource(R.string.settings_remote_pointer_speed), color = NsTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        stringResource(R.string.settings_controls_d_pad_cursor_velocity),
                                        color = NsTextSecondary,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                                Spacer(Modifier.width(16.dp))
                                NsActionButton(
                                    "Speed: ${state.pointerSpeed}",
                                    null,
                                    onClick = { viewModel.cyclePointerSpeed() }
                                )
                            }
                        }
                        item(key = "playback_help") {
                            InfoCard(
                                stringResource(R.string.settings_watching_a_series),
                                "Press Back during web playback to open player controls. Next episode is ready to select; Episodes lets you change the season or episode. Your last episode and source are remembered on this TV."
                            )
                        }
                    }

                    // =========================================================================
                    // 2. LIBRARY & DATA GROUP
                    // =========================================================================
                    SettingsSection.LIBRARY -> {
                        item(key = "backup_library") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(NsShape.cardRadius))
                                    .background(NsSurface1)
                                    .border(1.dp, NsSeparator, RoundedCornerShape(NsShape.cardRadius))
                                    .padding(20.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(stringResource(R.string.settings_export_library_to_json_backup), color = NsTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        stringResource(R.string.settings_export_your_watchlist_and_watched),
                                        color = NsTextSecondary,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                                Spacer(Modifier.width(16.dp))
                                NsActionButton(
                                    if (state.isExportingLibrary) stringResource(R.string.settings_exporting) else stringResource(R.string.settings_export_backup),
                                    null,
                                    enabled = !state.isExportingLibrary,
                                    onClick = {
                                        viewModel.exportLibrary { json ->
                                            if (json != null) {
                                                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                                    .setPrimaryClip(ClipData.newPlainText(context.getString(R.string.settings_nowshowing_tv_backup), json))
                                                exportedBackupJson = json
                                                showExportDialog = true
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        item(key = "restore_library") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(NsShape.cardRadius))
                                    .background(NsSurface1)
                                    .border(1.dp, NsSeparator, RoundedCornerShape(NsShape.cardRadius))
                                    .padding(20.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(stringResource(R.string.settings_import_library_from_json_restore), color = NsTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        stringResource(R.string.settings_restore_a_previously_exported_json),
                                        color = NsTextSecondary,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                                Spacer(Modifier.width(16.dp))
                                NsActionButton(
                                    if (state.isImportingLibrary) stringResource(R.string.settings_importing) else stringResource(R.string.settings_import_backup),
                                    null,
                                    enabled = !state.isImportingLibrary,
                                    onClick = { showImportDialog = true }
                                )
                            }
                        }
                        state.maintenanceMessage?.let { message -> item(key = "library_feedback") { Feedback(message) } }
                        item(key = "cache_clear") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(NsShape.cardRadius))
                                    .background(NsSurface1)
                                    .border(1.dp, NsSeparator, RoundedCornerShape(NsShape.cardRadius))
                                    .padding(20.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(stringResource(R.string.settings_clear_metadata_artwork_caches), color = NsTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        stringResource(R.string.settings_clear_downloaded_omdb_title_metadata),
                                        color = NsTextSecondary,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                                Spacer(Modifier.width(16.dp))
                                NsActionButton(
                                    if (state.isClearingCache) stringResource(R.string.settings_clearing) else stringResource(R.string.settings_clear_caches),
                                    null,
                                    enabled = !state.isClearingCache,
                                    onClick = { viewModel.clearCaches() }
                                )
                            }
                        }
                        item(key = "reset_data_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(NsShape.cardRadius))
                                    .background(NsSurface1)
                                    .border(1.dp, NsDestructive.copy(alpha = 0.3f), RoundedCornerShape(NsShape.cardRadius))
                                    .padding(20.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(stringResource(R.string.settings_reset_application_data), color = NsDestructive, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        stringResource(R.string.settings_wipe_recently_opened_history_watched),
                                        color = NsTextSecondary,
                                        fontSize = 16.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                                Spacer(Modifier.width(16.dp))
                                NsActionButton(
                                    stringResource(R.string.settings_reset_data),
                                    null,
                                    onClick = { showResetDialog = true }
                                )
                            }
                        }
                    }

                    // =========================================================================
                    // 3. PRIVACY & METADATA GROUP
                    // =========================================================================
                    SettingsSection.PRIVACY -> {
                        item(key = "filtering") {
                            SettingToggleItem(
                                stringResource(R.string.settings_ad_request_filtering),
                                stringResource(R.string.settings_block_requests_matched_by_the),
                                state.isDomainValidationEnabled,
                                viewModel::toggleDomainValidation
                            )
                        }
                        item(key = "tracking") {
                            SettingToggleItem(
                                stringResource(R.string.settings_tracker_blocking),
                                stringResource(R.string.settings_filter_telemetry_and_tracking_scripts),
                                state.isTrackerBlockingEnabled,
                                viewModel::toggleTrackerBlocking
                            )
                        }
                        item(key = "navigation") {
                            SettingToggleItem(
                                stringResource(R.string.settings_keep_player_page_contained),
                                stringResource(R.string.settings_restrict_web_player_navigations_to),
                                state.isRedirectIsolationEnabled,
                                viewModel::toggleRedirectIsolation
                            )
                        }
                        item(key = "filter_update") {
                            NsActionButton(
                                if (state.isUpdatingFilters) stringResource(R.string.settings_updating_filter_lists) else stringResource(R.string.settings_update_filter_lists_online),
                                null,
                                enabled = !state.isUpdatingFilters,
                                onClick = { viewModel.updateFiltersOnline() }
                            )
                            state.updateStatusMessage?.let { Feedback(it) }
                        }
                        item(key = "metadata_header") {
                            InfoCard(stringResource(R.string.settings_metadata_status), state.metadataStatus)
                            Text(
                                if (state.hasPersonalKey) "${state.personalKeyCount} personal OMDb key(s) active" else "Using shared demo metadata key",
                                color = NsAccent, fontSize = 16.sp, modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                        item(key = "metadata_keys") {
                            Text(stringResource(R.string.settings_personal_omdb_api_keys), color = NsTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(R.string.settings_enter_authorized_keys_separated_by),
                                color = NsTextSecondary,
                                fontSize = 16.sp,
                                lineHeight = 22.sp
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = metadataKey,
                                onValueChange = { metadataKey = it },
                                singleLine = true,
                                label = { Text(stringResource(R.string.settings_enter_omdb_keys)) },
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NsActionButton(stringResource(R.string.settings_save_personal_keys), null, enabled = metadataKey.isNotBlank()) {
                                    if (viewModel.saveMetadataKey(metadataKey)) metadataKey = ""
                                }
                                NsActionButton(
                                    if (isTestingKey) stringResource(R.string.settings_testing) else stringResource(R.string.settings_test_key),
                                    null,
                                    enabled = !isTestingKey && (metadataKey.isNotBlank() || state.hasPersonalKey),
                                    onClick = {
                                        isTestingKey = true
                                        testKeyFeedback = null
                                        val keyToTest = if (metadataKey.isNotBlank()) metadataKey else {
                                            context.getSharedPreferences("metadata", Context.MODE_PRIVATE).getString("key", "").orEmpty()
                                        }
                                        viewModel.testMetadataKey(keyToTest) { success, msg ->
                                            isTestingKey = false
                                            testKeyFeedback = if (success) "✓ $msg" else "✗ $msg"
                                        }
                                    }
                                )
                                if (state.hasPersonalKey) {
                                    NsActionButton(stringResource(R.string.settings_use_demo_key), null) { viewModel.saveMetadataKey("") }
                                }
                            }
                            testKeyFeedback?.let { feedback ->
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = feedback,
                                    color = if (feedback.startsWith("✓")) NsAccent else NsDestructive,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        item(key = "stats") {
                            InfoCard(
                                stringResource(R.string.settings_requests_blocked),
                                "Ads: ${state.totalThreatsBlocked}    Trackers: ${state.totalTrackersBlocked}    Redirects: ${state.totalRedirectsBlocked}"
                            )
                            Spacer(Modifier.height(8.dp))
                            NsActionButton(stringResource(R.string.settings_reset_blocking_counts), null) { viewModel.resetStatistics() }
                        }
                        if (state.exemptSources.isNotEmpty()) {
                            item(key = "exceptions_header") { Text(stringResource(R.string.settings_source_protection_exceptions), color = NsTextPrimary, fontSize = 20.sp) }
                            items(state.exemptSources.sorted(), key = { "exception:$it" }) { source ->
                                NsActionButton("Restore protection · $source", null) { viewModel.removeSourceExemption(source) }
                            }
                            item(key = "clear_exceptions") { NsActionButton(stringResource(R.string.settings_restore_protection_for_all_sources), null) { viewModel.clearSourceExceptions() } }
                        }
                        state.maintenanceMessage?.let { message -> item(key = "metadata_feedback") { Feedback(message) } }
                    }

                    // =========================================================================
                    // 4. ABOUT & SUPPORT GROUP
                    // =========================================================================
                    SettingsSection.ABOUT -> {
                        item(key = "about_card") {
                            InfoCard(
                                stringResource(R.string.app_name),
                                "An independent Android TV application for comfortable streaming.\n" +
                                "Version: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\n" +
                                "Variant: ${BuildConfig.BUILD_TYPE}\n" +
                                "Commit: ${BuildConfig.BUILD_COMMIT}"
                            )
                        }
                        item(key = "update_check") {
                            InfoCard(stringResource(R.string.settings_application_updates), stringResource(R.string.settings_check_if_a_newer_release))
                            Spacer(Modifier.height(8.dp))
                            NsActionButton(
                                if (checkingUpdate) stringResource(R.string.settings_checking_for_updates) else stringResource(R.string.settings_check_for_updates),
                                null,
                                enabled = !checkingUpdate
                            ) {
                                checkingUpdate = true
                                updateFeedback = null
                                coroutineScope.launch {
                                    when (val res = UpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)) {
                                        is UpdateCheckResult.UpdateAvailable -> {
                                            availableRelease = res.release
                                            showUpdateDialog = true
                                        }
                                        is UpdateCheckResult.UpToDate -> {
                                            updateFeedback = "You are running the latest version (${BuildConfig.VERSION_NAME})."
                                            android.widget.Toast.makeText(context, updateFeedback, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                        is UpdateCheckResult.Error -> {
                                            updateFeedback = res.message
                                            android.widget.Toast.makeText(context, updateFeedback, android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    }
                                    checkingUpdate = false
                                }
                            }
                            if (updateFeedback != null) {
                                Feedback(updateFeedback.orEmpty())
                            }
                        }
                        item(key = "remote_help") {
                            InfoCard(
                                stringResource(R.string.settings_remote_control_navigation),
                                "Browse: Directional arrows navigate cards and tabs; OK selects.\n" +
                                "Player: Arrows move the translucent pointer; OK clicks; hold an arrow to accelerate cursor.\n" +
                                "Back: Exits provider fullscreen first, opens app controls overlay next, and returns to title.\n" +
                                "Menu: Opens playback controls directly."
                            )
                            Spacer(Modifier.height(8.dp))
                            NsActionButton(
                                if (tipsReset) stringResource(R.string.settings_first_use_tips_will_appear) else stringResource(R.string.settings_show_first_use_tips_again),
                                null
                            ) {
                                context.getSharedPreferences("tv_remote_help", Context.MODE_PRIVATE).edit().putBoolean("seen", false).apply()
                                tipsReset = true
                            }
                        }
                        item(key = "health_diagnostics") {
                            InfoCard(stringResource(R.string.settings_system_diagnostics_memory), live)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NsActionButton(
                                    if (recording) stringResource(R.string.settings_stop_recording) else stringResource(R.string.settings_record_browsing_fps),
                                    null
                                ) {
                                    if (recording) com.nowshowing.tv.diagnostics.BrowsingRecorder.stop()
                                    else {
                                        val activity = context.findActivity()
                                        if (activity != null) {
                                            com.nowshowing.tv.diagnostics.BrowsingRecorder.start(activity.window)
                                            reportMessage = "Recording started. Navigate between screens, then return here."
                                        } else reportMessage = "Frame recording unavailable."
                                    }
                                }
                                NsActionButton(
                                    if (state.isRefreshingDiagnostics) stringResource(R.string.settings_capturing) else stringResource(R.string.settings_run_health_check),
                                    null,
                                    enabled = !state.isRefreshingDiagnostics
                                ) {
                                    com.nowshowing.tv.diagnostics.BrowsingRecorder.stop()
                                    viewModel.refreshDiagnostics()
                                }
                            }
                        }
                        if (state.healthReport != null) {
                            item(key = "health_report_actions") {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    NsActionButton(stringResource(R.string.settings_view_frozen_report), null, modifier = Modifier.focusRequester(reportFocus)) {
                                        photoReport = state.healthReport
                                        showReport = true
                                    }
                                    NsActionButton(stringResource(R.string.settings_copy_report_text), null) {
                                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                            .setPrimaryClip(ClipData.newPlainText(context.getString(R.string.settings_nowshowing_diagnostics), state.diagnosticText))
                                        reportMessage = "Diagnostics copied to clipboard."
                                    }
                                    NsActionButton(stringResource(R.string.settings_delete_report), null) {
                                        viewModel.deleteReport()
                                    }
                                }
                            }
                        }
                        if (reportMessage.isNotBlank()) item(key = "report_msg") { Feedback(reportMessage) }

                        // Developer & GitHub Links
                        listOf(
                            "Source Code (GitHub)" to "https://github.com/${BuildConfig.REPO_SLUG}",
                            "Releases & Downloads" to "https://github.com/${BuildConfig.REPO_SLUG}/releases",
                            "Report an Issue" to "https://github.com/${BuildConfig.REPO_SLUG}/issues",
                            "Developer Profile" to "https://github.com/smile-plzz",
                            "LinkedIn" to "https://www.linkedin.com/in/md-ismail-hossain-2938541b1/"
                        ).forEach { (label, url) ->
                            item(key = label) {
                                InfoCard(label, url)
                                Spacer(Modifier.height(4.dp))
                                NsActionButton("Open $label", null) {
                                    reportMessage = runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                                        "Opened $label."
                                    }.getOrElse { "No external browser available. The URL remains visible above." }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NsShape.cardRadius))
            .background(NsSurface1)
            .border(1.dp, NsSeparator, RoundedCornerShape(NsShape.cardRadius))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = NsTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(text, color = NsTextSecondary, fontSize = 16.sp, lineHeight = 22.sp)
    }
}

@Composable
private fun Feedback(message: String) {
    Text(message, color = NsAccent, fontSize = 16.sp, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 6.dp))
}

@Composable
private fun SettingToggleItem(title: String, description: String, enabled: Boolean, onToggle: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Row(
        Modifier
            .fillMaxWidth()
            .focusSurface(focused, CardShape, scale = 1f)
            .semantics { stateDescription = if (enabled) "On" else "Off" }
            .clickable(interactionSource = interaction, indication = null, role = Role.Switch, onClick = onToggle)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = NsTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(description, color = NsTextSecondary, fontSize = 16.sp, lineHeight = 22.sp)
        }
        Spacer(Modifier.width(20.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(if (enabled) NsAccent.copy(alpha = 0.25f) else NsSurface2)
                .border(
                    1.dp,
                    if (enabled) NsAccent else NsSeparator,
                    RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (enabled) stringResource(R.string.settings_on) else stringResource(R.string.settings_off),
                color = if (enabled) NsAccent else NsTextSecondary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
