package com.example.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.example.auth.AuthManager
import com.example.model.AccentTheme
import com.example.model.AppFontChoice
import com.example.model.LayoutDirectionMode
import com.example.model.SearchEngine
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.AddBookmarkDialog
import com.example.ui.components.BookmarksSheetContent
import com.example.ui.components.CustomError405Page
import com.example.ui.components.DownloadsSheetContent
import com.example.ui.components.ExtensionsSheetContent
import com.example.ui.components.HistoryAndSyncSheetContent
import com.example.ui.components.NewTabPinterestGrid
import com.example.ui.components.OperaSidebar
import com.example.ui.components.PasswordsVaultSheetContent
import com.example.ui.components.ReaderModeSheetContent
import com.example.ui.components.SettingsProfileSheetContent
import com.example.ui.components.TabsSheetContent
import com.example.ui.theme.IncognitoViolet
import com.example.ui.theme.KaiBrowserTheme
import com.example.ui.theme.ShieldEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    initialExternalUrl: String? = null
) {
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
    val readerArticle by viewModel.readerArticle.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val darkMode by viewModel.darkMode.collectAsStateWithLifecycle()
    val sidebarExpanded by viewModel.sidebarExpanded.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val bookmarksState by viewModel.bookmarksState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val passwordsState by viewModel.passwordsState.collectAsStateWithLifecycle()
    val extensionsState by viewModel.extensionsState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: UserProfile()
    val bookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()
    val history = (historyState as? UiState.Success)?.data.orEmpty()
    val credentials = (passwordsState as? UiState.Success)?.data.orEmpty()
    val extensions = (extensionsState as? UiState.Success)?.data.orEmpty()

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var showAddBookmarkDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialExternalUrl) {
        if (!initialExternalUrl.isNullOrBlank()) {
            viewModel.openNewTab(initialExternalUrl)
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    BackHandler(enabled = activeSheet != BrowserSheet.NONE || activeTab.httpErrorCode != null || activeTab.canGoBack || !activeTab.url.startsWith("kai://")) {
        when {
            activeSheet != BrowserSheet.NONE -> viewModel.openSheet(BrowserSheet.NONE)
            activeTab.httpErrorCode != null -> viewModel.dismissHttpError()
            activeTab.canGoBack -> viewModel.goBack()
            !activeTab.url.startsWith("kai://") -> viewModel.navigateActiveTab("kai://home")
        }
    }

    KaiBrowserTheme(
        darkTheme = darkMode,
        accentTheme = AccentTheme.fromRaw(profile.accentTheme),
        appFont = AppFontChoice.fromRaw(profile.appFont),
        layoutDirectionMode = LayoutDirectionMode.fromRaw(profile.layoutDir)
    ) {
        var omniboxText by remember(activeTab.id, activeTab.url) {
            mutableStateOf(if (activeTab.url == "kai://home") "" else activeTab.url)
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    // Floating Minimalist Top Omnibox
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (activeTab.incognito) {
                            IncognitoViolet.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        },
                        tonalElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .border(
                                1.dp,
                                if (activeTab.incognito) IncognitoViolet.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                RoundedCornerShape(24.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.toggleSidebar() },
                                modifier = Modifier.testTag("toggle_sidebar_btn")
                            ) {
                                Icon(
                                    Icons.Rounded.ViewSidebar,
                                    contentDescription = "Toggle Opera sidebar",
                                    tint = if (sidebarExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Icon(
                                imageVector = if (activeTab.incognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Shield,
                                contentDescription = "Privacy shield",
                                tint = if (activeTab.incognito) IncognitoViolet else ShieldEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (omniboxText.isEmpty()) {
                                    Text(
                                        text = if (activeTab.incognito) "جستجوی ناشناس..." else "جستجو یا آدرس سایت...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = omniboxText,
                                    onValueChange = { omniboxText = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            focusManager.clearFocus()
                                            viewModel.navigateActiveTab(omniboxText)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("omnibox_input")
                                )
                            }

                            if (!activeTab.url.startsWith("kai://")) {
                                IconButton(
                                    onClick = { viewModel.openReaderMode() },
                                    modifier = Modifier.testTag("reader_mode_btn")
                                ) {
                                    Icon(
                                        Icons.Rounded.MenuBook,
                                        contentDescription = "Reader mode",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.bookmarkCurrentPage(pinnedToSidebar = false) },
                                    modifier = Modifier.testTag("bookmark_page_btn")
                                ) {
                                    Icon(
                                        Icons.Rounded.BookmarkBorder,
                                        contentDescription = "Bookmark page"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (activeTab.loading) viewModel.engine.stopLoading(activeTab.id)
                                        else viewModel.reload()
                                    },
                                    modifier = Modifier.testTag("reload_btn")
                                ) {
                                    Icon(
                                        if (activeTab.loading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                        contentDescription = "Reload or stop"
                                    )
                                }
                            } else if (omniboxText.isNotEmpty()) {
                                IconButton(onClick = { omniboxText = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear address bar")
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = activeTab.loading) {
                        LinearProgressIndicator(
                            progress = { (activeTab.progress / 100f).coerceIn(0.05f, 1f) },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .padding(horizontal = 24.dp)
                        )
                    }

                    // Main Workspace: Opera Sidebar + Viewport
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        OperaSidebar(
                            visible = sidebarExpanded,
                            pinnedBookmarks = bookmarks.filter { it.pinnedToSidebar },
                            activeSheet = activeSheet,
                            onGoHome = { viewModel.navigateActiveTab("kai://home") },
                            onOpenUrl = { url -> viewModel.navigateActiveTab(url) },
                            onOpenSheet = { sheet -> viewModel.openSheet(sheet) }
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            when {
                                activeTab.httpErrorCode != null -> {
                                    CustomError405Page(
                                        statusCode = activeTab.httpErrorCode ?: 405,
                                        reason = activeTab.httpErrorMessage ?: "Method Not Allowed",
                                        failedUrl = activeTab.errorUrl ?: activeTab.url,
                                        onRetryGet = { viewModel.reload() },
                                        onGoHome = { viewModel.navigateActiveTab("kai://home") }
                                    )
                                }

                                activeTab.url.startsWith("kai://") -> {
                                    NewTabPinterestGrid(
                                        profile = profile,
                                        bookmarks = bookmarks,
                                        telemetry = telemetry,
                                        incognito = activeTab.incognito,
                                        onSearch = { q, eng ->
                                            viewModel.navigateActiveTab(q, overrideEngine = eng)
                                        },
                                        onSelectSearchEngine = { eng ->
                                            viewModel.updateSearchEngine(eng)
                                        },
                                        onOpenUrl = { url -> viewModel.navigateActiveTab(url) },
                                        onTogglePin = { bm -> viewModel.toggleBookmarkPin(bm) },
                                        onAddShortcutClick = { showAddBookmarkDialog = true },
                                        onSleepTabsClick = { viewModel.sleepAllInactiveTabs() }
                                    )
                                }

                                else -> {
                                    AndroidView(
                                        factory = { ctx -> FrameLayout(ctx) },
                                        update = { container ->
                                            val wv = viewModel.engine.getOrCreateWebView(activeTab)
                                            if (wv.parent !== container) {
                                                (wv.parent as? ViewGroup)?.removeView(wv)
                                                container.removeAllViews()
                                                container.addView(wv)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(bottom = 68.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating Minimal Bottom Control Bar
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            RoundedCornerShape(28.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { viewModel.goBack() },
                            enabled = activeTab.canGoBack,
                            modifier = Modifier.testTag("nav_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        IconButton(
                            onClick = { viewModel.goForward() },
                            enabled = activeTab.canGoForward,
                            modifier = Modifier.testTag("nav_forward_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward")
                        }
                        IconButton(
                            onClick = { viewModel.navigateActiveTab("kai://home") },
                            modifier = Modifier.testTag("nav_home_btn")
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = "Home")
                        }

                        // Tabs Counter Pill
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                .clickable { viewModel.openSheet(BrowserSheet.TABS) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("open_tabs_sheet_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabs.size.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = { viewModel.openSheet(BrowserSheet.SETTINGS_PROFILE) },
                            modifier = Modifier.testTag("open_profile_settings_btn")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Profile & customization")
                        }
                    }
                }
            }
        }

        if (activeSheet != BrowserSheet.NONE) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { viewModel.openSheet(BrowserSheet.NONE) },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
            ) {
                when (activeSheet) {
                    BrowserSheet.TABS -> TabsSheetContent(
                        tabs = tabs,
                        activeTabId = activeTabId,
                        telemetry = telemetry,
                        onSelectTab = { viewModel.selectTab(it) },
                        onCloseTab = { viewModel.closeTab(it) },
                        onHibernateTab = { viewModel.hibernateTab(it) },
                        onSleepAllInactive = { viewModel.sleepAllInactiveTabs() },
                        onNewTab = { incognito -> viewModel.openNewTab(incognito = incognito) }
                    )

                    BrowserSheet.BOOKMARKS -> BookmarksSheetContent(
                        bookmarks = bookmarks,
                        onOpenUrl = { url ->
                            viewModel.openSheet(BrowserSheet.NONE)
                            viewModel.navigateActiveTab(url)
                        },
                        onTogglePin = { viewModel.toggleBookmarkPin(it) },
                        onDelete = { viewModel.deleteBookmark(it) },
                        onAddClick = { showAddBookmarkDialog = true }
                    )

                    BrowserSheet.HISTORY_SYNC -> HistoryAndSyncSheetContent(
                        history = history,
                        onOpenUrl = { url ->
                            viewModel.openSheet(BrowserSheet.NONE)
                            viewModel.navigateActiveTab(url)
                        },
                        onDeleteEntry = { viewModel.deleteHistoryEntry(it) },
                        onClearAll = { viewModel.clearAllHistory() },
                        onExportSyncBundle = { viewModel.exportSyncBundleJson() },
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    )

                    BrowserSheet.PASSWORDS -> PasswordsVaultSheetContent(
                        credentials = credentials,
                        revealPassword = { viewModel.revealPassword(it) },
                        onSaveCredential = { s, u, user, pw, notes ->
                            viewModel.savePassword(s, u, user, pw, notes)
                        },
                        onDeleteCredential = { viewModel.deletePassword(it) }
                    )

                    BrowserSheet.DOWNLOADS -> DownloadsSheetContent(
                        downloads = downloads,
                        onStartManualDownload = { viewModel.startManualDownload(it) },
                        onCancel = { viewModel.cancelDownload(it) },
                        onDelete = { viewModel.deleteDownload(it) },
                        onOpen = { viewModel.openDownload(it) }
                    )

                    BrowserSheet.EXTENSIONS -> ExtensionsSheetContent(
                        extensions = extensions,
                        onToggleExtension = { viewModel.toggleExtension(it) },
                        onAddExtension = { name, desc, body, host ->
                            viewModel.addExtension(name, desc, body, host)
                        },
                        onDeleteExtension = { viewModel.deleteExtension(it) }
                    )

                    BrowserSheet.READER -> ReaderModeSheetContent(article = readerArticle)

                    BrowserSheet.SETTINGS_PROFILE -> SettingsProfileSheetContent(
                        profile = profile,
                        darkMode = darkMode,
                        onToggleDarkMode = { viewModel.toggleDarkMode() },
                        onUpdateDisplayName = { viewModel.updateDisplayName(it) },
                        onSelectAccent = { viewModel.updateAccentTheme(it) },
                        onSelectFont = { viewModel.updateAppFont(it) },
                        onSelectSearchEngine = { viewModel.updateSearchEngine(it) },
                        onSelectLayoutDirection = { viewModel.updateLayoutDirection(it) },
                        onToggleAdBlock = { viewModel.updateAdBlock(it) },
                        onToggleHttpsOnly = { viewModel.updateHttpsOnly(it) },
                        onToggleDnsLeak = { viewModel.updateDnsLeakProtection(it) },
                        onToggleWebRtcBlock = { viewModel.updateWebRtcBlock(it) },
                        onToggleInjectFontToWeb = { viewModel.updateInjectFontToWeb(it) },
                        onUpdateSleepMinutes = { viewModel.updateSleepMinutes(it) },
                        onPreview405Page = { viewModel.triggerSample405Page() },
                        onSignOut = {
                            viewModel.openSheet(BrowserSheet.NONE)
                            AuthManager.signOut(credentialManager, scope)
                        }
                    )

                    BrowserSheet.NONE -> Unit
                }
            }
        }

        if (showAddBookmarkDialog) {
            AddBookmarkDialog(
                initialTitle = if (activeTab.url == "kai://home") "" else activeTab.title,
                initialUrl = if (activeTab.url == "kai://home") "" else activeTab.url,
                onDismiss = { showAddBookmarkDialog = false },
                onConfirm = { title, url, cat, pin, hex ->
                    viewModel.addCustomBookmark(title, url, cat, pin, hex)
                    showAddBookmarkDialog = false
                }
            )
        }
    }
}
