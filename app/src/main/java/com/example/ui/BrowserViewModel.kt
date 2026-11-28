package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.browser.BrowserEngine
import com.example.browser.BrowserEngineCallbacks
import com.example.data.BrowserSyncRepository
import com.example.data.DownloadRepository
import com.example.data.VaultCrypto
import com.example.model.AccentTheme
import com.example.model.AppFontChoice
import com.example.model.BookmarkItem
import com.example.model.BrowserExtension
import com.example.model.BrowserTab
import com.example.model.DownloadItem
import com.example.model.HistoryEntry
import com.example.model.LayoutDirectionMode
import com.example.model.ReaderArticle
import com.example.model.SavedCredential
import com.example.model.SearchEngine
import com.example.model.SystemTelemetry
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class BrowserSheet {
    NONE,
    TABS,
    BOOKMARKS,
    HISTORY_SYNC,
    PASSWORDS,
    DOWNLOADS,
    EXTENSIONS,
    READER,
    SETTINGS_PROFILE
}

class BrowserViewModel(
    private val syncRepository: BrowserSyncRepository,
    private val downloadRepository: DownloadRepository,
    engineFactory: (BrowserEngineCallbacks) -> BrowserEngine,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "BrowserVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val initialTabId = "tab_${UUID.randomUUID().toString().take(8)}"
    private val _tabs = MutableStateFlow(
        listOf(BrowserTab(id = initialTabId, title = "Kai Start", url = "kai://home"))
    )
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTabId)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _activeSheet = MutableStateFlow(BrowserSheet.NONE)
    val activeSheet: StateFlow<BrowserSheet> = _activeSheet.asStateFlow()

    private val _readerArticle = MutableStateFlow<ReaderArticle?>(null)
    val readerArticle: StateFlow<ReaderArticle?> = _readerArticle.asStateFlow()

    private val _telemetry = MutableStateFlow(SystemTelemetry())
    val telemetry: StateFlow<SystemTelemetry> = _telemetry.asStateFlow()

    private val _darkMode = MutableStateFlow(true)
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    private val _sidebarExpanded = MutableStateFlow(true)
    val sidebarExpanded: StateFlow<Boolean> = _sidebarExpanded.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val pendingSearchQueries = mutableMapOf<String, Pair<String, String>>()

    val downloads: StateFlow<List<DownloadItem>> = downloadRepository.downloads

    val profileState: StateFlow<UiState<UserProfile>> = syncRepository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            UiState.Success(profile ?: UserProfile(userId = currentUserId))
        }
        .unwrapFirestoreErrors("profile")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val bookmarksState: StateFlow<UiState<List<BookmarkItem>>> = syncRepository.observeBookmarks(currentUserId)
        .map<List<BookmarkItem>, UiState<List<BookmarkItem>>> { UiState.Success(it) }
        .unwrapFirestoreErrors("bookmarks")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val historyState: StateFlow<UiState<List<HistoryEntry>>> = syncRepository.observeHistory(currentUserId)
        .map<List<HistoryEntry>, UiState<List<HistoryEntry>>> { UiState.Success(it) }
        .unwrapFirestoreErrors("history")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val passwordsState: StateFlow<UiState<List<SavedCredential>>> = syncRepository.observePasswords(currentUserId)
        .map<List<SavedCredential>, UiState<List<SavedCredential>>> { UiState.Success(it) }
        .unwrapFirestoreErrors("passwords")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val extensionsState: StateFlow<UiState<List<BrowserExtension>>> = syncRepository.observeExtensions(currentUserId)
        .map<List<BrowserExtension>, UiState<List<BrowserExtension>>> { UiState.Success(it) }
        .unwrapFirestoreErrors("extensions")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val engine: BrowserEngine = engineFactory(
        BrowserEngineCallbacks(
            onPageStarted = { tabId, url ->
                _tabs.update { list ->
                    list.map {
                        if (it.id == tabId) {
                            it.copy(
                                url = url,
                                loading = true,
                                progress = 15,
                                httpErrorCode = null,
                                httpErrorMessage = null,
                                errorUrl = null,
                                lastActiveAt = System.currentTimeMillis()
                            )
                        } else it
                    }
                }
            },
            onPageFinished = { tabId, url, title, canBack, canForward ->
                var incognitoTab = false
                _tabs.update { list ->
                    list.map {
                        if (it.id == tabId) {
                            incognitoTab = it.incognito
                            it.copy(
                                url = url,
                                title = title.ifBlank { url },
                                loading = false,
                                progress = 100,
                                canGoBack = canBack,
                                canGoForward = canForward,
                                lastActiveAt = System.currentTimeMillis()
                            )
                        } else it
                    }
                }
                if (!incognitoTab && !url.startsWith("kai://")) {
                    val searchMeta = pendingSearchQueries.remove(tabId)
                    viewModelScope.launch {
                        syncRepository.recordHistory(
                            title = title,
                            url = url,
                            searchQuery = searchMeta?.first.orEmpty(),
                            engineName = searchMeta?.second.orEmpty()
                        )
                    }
                } else {
                    pendingSearchQueries.remove(tabId)
                }
            },
            onProgressChanged = { tabId, progress, title ->
                _tabs.update { list ->
                    list.map {
                        if (it.id == tabId) {
                            it.copy(
                                progress = progress,
                                loading = progress < 100,
                                title = title.ifBlank { it.title }
                            )
                        } else it
                    }
                }
            },
            onTrackerBlocked = { tabId ->
                _tabs.update { list ->
                    list.map {
                        if (it.id == tabId) it.copy(blockedCount = it.blockedCount + 1) else it
                    }
                }
            },
            onHttpError = { tabId, statusCode, reason, url ->
                _tabs.update { list ->
                    list.map {
                        if (it.id == tabId) {
                            it.copy(
                                loading = false,
                                httpErrorCode = statusCode,
                                httpErrorMessage = reason,
                                errorUrl = url
                            )
                        } else it
                    }
                }
            },
            onDownloadRequested = { url, contentDisposition, mimeType ->
                val item = downloadRepository.startDownload(url, contentDisposition, mimeType)
                _snackbarMessage.value = "Downloading ${item.fileName}"
                _activeSheet.value = BrowserSheet.DOWNLOADS
            },
            onOpenNewTabRequested = { url ->
                openNewTab(url = url, incognito = false)
            }
        )
    )

    init {
        Firebase.auth.currentUser?.let { user ->
            viewModelScope.launch {
                syncRepository.ensureUserInitialized(user)
            }
        }

        // Sync runtime WebView config whenever profile or extensions update
        viewModelScope.launch {
            combine(profileState, extensionsState) { pState, eState ->
                val profile = (pState as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)
                val extensions = (eState as? UiState.Success)?.data ?: emptyList()
                profile to extensions
            }.collect { (profile, extensions) ->
                engine.updateRuntimeConfig(profile, extensions)
            }
        }

        // Periodic RAM/CPU telemetry sampler & auto-hibernation engine for idle tabs
        viewModelScope.launch {
            while (true) {
                val currentTabs = _tabs.value
                _telemetry.value = engine.sampleTelemetry(currentTabs)

                val profile = (profileState.value as? UiState.Success)?.data
                val sleepMinutes = profile?.sleepTabsAfterMinutes ?: 5L
                if (sleepMinutes > 0) {
                    val thresholdMs = sleepMinutes * 60_000L
                    val now = System.currentTimeMillis()
                    val activeId = _activeTabId.value
                    currentTabs.forEach { tab ->
                        if (tab.id != activeId &&
                            !tab.sleeping &&
                            !tab.url.startsWith("kai://") &&
                            now - tab.lastActiveAt > thresholdMs
                        ) {
                            hibernateTab(tab.id)
                        }
                    }
                }
                delay(15_000L)
            }
        }
    }

    private fun <T> Flow<UiState<T>>.unwrapFirestoreErrors(label: String): Flow<UiState<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $label", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync $label"))
        }

    fun navigateActiveTab(rawInput: String, overrideEngine: SearchEngine? = null) {
        val profile = (profileState.value as? UiState.Success)?.data ?: UserProfile()
        val chosenEngine = overrideEngine ?: SearchEngine.fromRaw(profile.searchEngine)
        val currentTab = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: return

        val (resolvedUrl, searchQuery) = BrowserEngine.resolveOmniboxInput(rawInput, chosenEngine)
        if (searchQuery.isNotBlank()) {
            pendingSearchQueries[currentTab.id] = searchQuery to chosenEngine.displayName
        }
        _tabs.update { list ->
            list.map {
                if (it.id == currentTab.id) {
                    it.copy(
                        url = resolvedUrl,
                        title = if (resolvedUrl == "kai://home") "Kai Start" else it.title,
                        sleeping = false,
                        httpErrorCode = null,
                        httpErrorMessage = null,
                        errorUrl = null,
                        lastActiveAt = System.currentTimeMillis()
                    )
                } else it
            }
        }
        if (!resolvedUrl.startsWith("kai://")) {
            engine.loadUrl(currentTab.copy(url = resolvedUrl, sleeping = false), rawInput, chosenEngine)
        }
    }

    fun openNewTab(url: String = "kai://home", incognito: Boolean = false) {
        val newId = "tab_${UUID.randomUUID().toString().take(8)}"
        val newTab = BrowserTab(
            id = newId,
            title = if (incognito) "Incognito Tab" else if (url == "kai://home") "Kai Start" else url,
            url = url,
            incognito = incognito
        )
        _tabs.update { it + newTab }
        _activeTabId.value = newId
        _activeSheet.value = BrowserSheet.NONE
        if (!url.startsWith("kai://")) {
            val profile = (profileState.value as? UiState.Success)?.data ?: UserProfile()
            engine.loadUrl(newTab, url, SearchEngine.fromRaw(profile.searchEngine))
        }
    }

    fun selectTab(tabId: String) {
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    it.copy(sleeping = false, lastActiveAt = System.currentTimeMillis())
                } else it
            }
        }
        _activeTabId.value = tabId
        _activeSheet.value = BrowserSheet.NONE
    }

    fun closeTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        engine.closeTab(tabId, target.incognito)
        val remaining = _tabs.value.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val freshId = "tab_${UUID.randomUUID().toString().take(8)}"
            _tabs.value = listOf(BrowserTab(id = freshId, title = "Kai Start", url = "kai://home"))
            _activeTabId.value = freshId
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                _activeTabId.value = remaining.last().id
            }
        }
    }

    fun hibernateTab(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.url.startsWith("kai://") || tab.sleeping) return
        val savedBundle = engine.hibernateTab(tabId)
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    it.copy(sleeping = true, loading = false, savedWebState = savedBundle)
                } else it
            }
        }
        _telemetry.value = engine.sampleTelemetry(_tabs.value)
    }

    fun sleepAllInactiveTabs() {
        val activeId = _activeTabId.value
        var slept = 0
        _tabs.value.forEach { tab ->
            if (tab.id != activeId && !tab.sleeping && !tab.url.startsWith("kai://")) {
                hibernateTab(tab.id)
                slept++
            }
        }
        _snackbarMessage.value = if (slept > 0) "Hibernated $slept inactive tab(s) — RAM freed" else "No active background web tabs to sleep"
    }

    fun triggerSample405Page() {
        val activeId = _activeTabId.value
        _tabs.update { list ->
            list.map {
                if (it.id == activeId) {
                    it.copy(
                        httpErrorCode = 405,
                        httpErrorMessage = "Method Not Allowed — Blocked unsafe HTTP method or endpoint policy",
                        errorUrl = it.url.takeUnless { u -> u == "kai://home" } ?: "https://api.example.com/method-check"
                    )
                } else it
            }
        }
        _activeSheet.value = BrowserSheet.NONE
    }

    fun dismissHttpError() {
        val activeId = _activeTabId.value
        _tabs.update { list ->
            list.map {
                if (it.id == activeId) it.copy(httpErrorCode = null, httpErrorMessage = null, errorUrl = null) else it
            }
        }
    }

    fun goBack() = engine.goBack(_activeTabId.value)
    fun goForward() = engine.goForward(_activeTabId.value)
    fun reload() {
        dismissHttpError()
        engine.reload(_activeTabId.value)
    }

    fun openReaderMode() {
        val activeTab = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: return
        if (activeTab.url.startsWith("kai://")) {
            _snackbarMessage.value = "Open a webpage first to use Reader Mode"
            return
        }
        engine.extractReaderArticle(activeTab.id) { article ->
            if (article != null && article.paragraphs.isNotEmpty()) {
                _readerArticle.value = article
                _activeSheet.value = BrowserSheet.READER
            } else {
                _snackbarMessage.value = "Could not extract article text from this page"
            }
        }
    }

    fun openSheet(sheet: BrowserSheet) {
        _activeSheet.value = sheet
    }

    fun toggleDarkMode() {
        _darkMode.update { !it }
    }

    fun toggleSidebar() {
        _sidebarExpanded.update { !it }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    // --- Cloud-Synced User Profile & Preferences ---
    fun updateAccentTheme(theme: AccentTheme) = updatePref("accentTheme", theme.name)
    fun updateAppFont(font: AppFontChoice) = updatePref("appFont", font.name)
    fun updateSearchEngine(engineChoice: SearchEngine) = updatePref("searchEngine", engineChoice.name)
    fun updateLayoutDirection(mode: LayoutDirectionMode) = updatePref("layoutDir", mode.name)
    fun updateAdBlock(enabled: Boolean) = updatePref("adBlockEnabled", enabled)
    fun updateHttpsOnly(enabled: Boolean) = updatePref("httpsOnlyEnabled", enabled)
    fun updateDnsLeakProtection(enabled: Boolean) = updatePref("dnsLeakProtection", enabled)
    fun updateWebRtcBlock(enabled: Boolean) = updatePref("webRtcBlockEnabled", enabled)
    fun updateInjectFontToWeb(enabled: Boolean) = updatePref("injectFontToWeb", enabled)
    fun updateSleepMinutes(minutes: Long) = updatePref("sleepTabsAfterMinutes", minutes.coerceIn(0L, 120L))
    fun updateDisplayName(name: String) {
        val clean = name.trim().take(60)
        if (clean.isNotBlank()) updatePref("displayName", clean)
    }

    private fun updatePref(key: String, value: Any) {
        viewModelScope.launch {
            val res = syncRepository.updateProfilePreferences(mapOf(key to value))
            if (res.isFailure) {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to sync setting"
            }
        }
    }

    // --- Bookmarks & Opera Sidebar Shortcuts ---
    fun bookmarkCurrentPage(pinnedToSidebar: Boolean = false) {
        val tab = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: return
        if (tab.url.startsWith("kai://")) return
        val profile = (profileState.value as? UiState.Success)?.data
        val accentHex = AccentTheme.fromRaw(profile?.accentTheme).primaryHex
        viewModelScope.launch {
            val res = syncRepository.addBookmark(
                title = tab.title.ifBlank { tab.url },
                url = tab.url,
                category = if (pinnedToSidebar) "Sidebar" else "Speed Dial",
                pinnedToSidebar = pinnedToSidebar,
                accentHex = accentHex
            )
            _snackbarMessage.value = if (res.isSuccess) "Saved & synced shortcut" else "Could not save bookmark"
        }
    }

    fun addCustomBookmark(title: String, url: String, category: String, pinnedToSidebar: Boolean, accentHex: String) {
        val formattedUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        viewModelScope.launch {
            val res = syncRepository.addBookmark(title, formattedUrl, category, pinnedToSidebar, accentHex)
            _snackbarMessage.value = if (res.isSuccess) "Shortcut added" else res.exceptionOrNull()?.localizedMessage ?: "Failed"
        }
    }

    fun toggleBookmarkPin(bookmark: BookmarkItem) {
        viewModelScope.launch {
            syncRepository.toggleBookmarkSidebarPin(bookmark.id, !bookmark.pinnedToSidebar)
        }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch { syncRepository.deleteBookmark(id) }
    }

    // --- History ---
    fun deleteHistoryEntry(id: String) {
        viewModelScope.launch { syncRepository.deleteHistoryEntry(id) }
    }

    fun clearAllHistory() {
        val items = (historyState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch { syncRepository.clearAllHistory(items) }
    }

    // --- Password Vault ---
    fun savePassword(siteName: String, siteUrl: String, username: String, password: String, notes: String) {
        val formattedUrl = if (siteUrl.startsWith("http://") || siteUrl.startsWith("https://")) siteUrl else "https://$siteUrl"
        viewModelScope.launch {
            val res = syncRepository.saveCredential(siteName, formattedUrl, username, password, notes)
            _snackbarMessage.value = if (res.isSuccess) "Credential encrypted & synced" else res.exceptionOrNull()?.localizedMessage ?: "Failed"
        }
    }

    fun revealPassword(credential: SavedCredential): String =
        VaultCrypto.decrypt(credential.secretValue, currentUserId)

    fun deletePassword(id: String) {
        viewModelScope.launch { syncRepository.deleteCredential(id) }
    }

    // --- Extensions / Userscripts ---
    fun addExtension(name: String, description: String, scriptBody: String, matchHost: String) {
        viewModelScope.launch {
            val res = syncRepository.addExtension(name, description, scriptBody, matchHost)
            _snackbarMessage.value = if (res.isSuccess) "Extension installed & synced" else res.exceptionOrNull()?.localizedMessage ?: "Failed"
        }
    }

    fun toggleExtension(ext: BrowserExtension) {
        viewModelScope.launch { syncRepository.toggleExtension(ext.id, !ext.enabled) }
    }

    fun deleteExtension(id: String) {
        viewModelScope.launch { syncRepository.deleteExtension(id) }
    }

    // --- Downloads ---
    fun startManualDownload(url: String) {
        if (url.isBlank()) return
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        downloadRepository.startDownload(normalized)
    }

    fun cancelDownload(id: String) = downloadRepository.cancelDownload(id)
    fun deleteDownload(id: String) = downloadRepository.deleteDownload(id)
    fun openDownload(item: DownloadItem): Boolean = downloadRepository.openDownloadedFile(item)

    // --- PC Companion JSON Export ---
    fun exportSyncBundleJson(): String {
        val profile = (profileState.value as? UiState.Success)?.data
        val bookmarks = (bookmarksState.value as? UiState.Success)?.data.orEmpty()
        val history = (historyState.value as? UiState.Success)?.data.orEmpty()
        val extensions = (extensionsState.value as? UiState.Success)?.data.orEmpty()

        return JSONObject().apply {
            put("app", "Kai Browser Sync Bundle")
            put("userId", currentUserId)
            put("displayName", profile?.displayName ?: "Kai Explorer")
            put("searchEngine", profile?.searchEngine ?: SearchEngine.GOOGLE.name)
            put("accentTheme", profile?.accentTheme ?: AccentTheme.CRIMSON.name)
            put("bookmarks", JSONArray().apply {
                bookmarks.forEach { bm ->
                    put(JSONObject().apply {
                        put("title", bm.title)
                        put("url", bm.url)
                        put("pinnedToSidebar", bm.pinnedToSidebar)
                    })
                }
            })
            put("recentHistory", JSONArray().apply {
                history.take(50).forEach { h ->
                    put(JSONObject().apply {
                        put("title", h.title)
                        put("url", h.url)
                        put("searchQuery", h.searchQuery)
                        put("engine", h.engineName)
                    })
                }
            })
            put("extensions", JSONArray().apply {
                extensions.forEach { ext ->
                    put(JSONObject().apply {
                        put("name", ext.name)
                        put("enabled", ext.enabled)
                        put("matchHost", ext.matchHost)
                    })
                }
            })
        }.toString(2)
    }

    override fun onCleared() {
        super.onCleared()
        engine.destroyAll()
    }
}
