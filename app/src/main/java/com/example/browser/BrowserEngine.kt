package com.example.browser

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Debug
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.AppFontChoice
import com.example.model.BrowserExtension
import com.example.model.BrowserTab
import com.example.model.ReaderArticle
import com.example.model.SearchEngine
import com.example.model.SystemTelemetry
import com.example.model.UserProfile
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URLEncoder

data class BrowserEngineCallbacks(
    val onPageStarted: (tabId: String, url: String) -> Unit,
    val onPageFinished: (tabId: String, url: String, title: String, canBack: Boolean, canForward: Boolean) -> Unit,
    val onProgressChanged: (tabId: String, progress: Int, title: String) -> Unit,
    val onTrackerBlocked: (tabId: String) -> Unit,
    val onHttpError: (tabId: String, statusCode: Int, reason: String, url: String) -> Unit,
    val onDownloadRequested: (url: String, contentDisposition: String?, mimeType: String?) -> Unit,
    val onOpenNewTabRequested: (url: String) -> Unit
)

class BrowserEngine(
    private val context: Context,
    private val callbacks: BrowserEngineCallbacks
) {
    private val webViews = mutableMapOf<String, WebView>()
    private var currentProfile: UserProfile = UserProfile()
    private var activeExtensions: List<BrowserExtension> = emptyList()

    private val emptyResponseBytes = ByteArray(0)

    private val trackerHosts = hashSetOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "google-analytics.com", "googletagmanager.com", "adservice.google.com",
        "connect.facebook.net", "pixel.facebook.com", "an.facebook.com",
        "taboola.com", "outbrain.com", "hotjar.com", "mixpanel.com",
        "segment.io", "api.segment.io", "amplitude.com", "criteo.com",
        "pubmatic.com", "rubiconproject.com", "openx.net", "adnxs.com",
        "scorecardresearch.com", "quantserve.com", "chartbeat.com",
        "mc.yandex.ru", "ads.twitter.com", "analytics.tiktok.com",
        "bat.bing.com", "clarity.ms", "appsflyer.com", "branch.io"
    )

    fun updateRuntimeConfig(profile: UserProfile, extensions: List<BrowserExtension>) {
        currentProfile = profile
        activeExtensions = extensions.filter { it.enabled }
        webViews.values.forEach { wv ->
            applyPrivacySettings(wv, incognito = wv.tag == "incognito")
        }
    }

    fun getOrCreateWebView(tab: BrowserTab): WebView {
        webViews[tab.id]?.let { existing ->
            existing.onResume()
            return existing
        }

        val wv = createConfiguredWebView(tab)
        if (tab.savedWebState != null) {
            wv.restoreState(tab.savedWebState)
        } else if (tab.url.isNotBlank() && !tab.url.startsWith("kai://")) {
            loadUrlOnWebView(wv, tab.url)
        }
        webViews[tab.id] = wv
        return wv
    }

    fun loadUrl(tab: BrowserTab, input: String, searchEngine: SearchEngine): Pair<String, String> {
        val resolved = resolveOmniboxInput(input, searchEngine)
        if (!resolved.first.startsWith("kai://")) {
            val wv = getOrCreateWebView(tab)
            loadUrlOnWebView(wv, resolved.first)
        }
        return resolved
    }

    private fun loadUrlOnWebView(wv: WebView, rawUrl: String) {
        val target = if (currentProfile.httpsOnlyEnabled && rawUrl.startsWith("http://")) {
            "https://" + rawUrl.removePrefix("http://")
        } else {
            rawUrl
        }
        val headers = mutableMapOf<String, String>()
        if (currentProfile.dnsLeakProtection) {
            headers["DNT"] = "1"
            headers["Sec-GPC"] = "1"
        }
        wv.loadUrl(target, headers)
    }

    fun goBack(tabId: String) {
        webViews[tabId]?.let { if (it.canGoBack()) it.goBack() }
    }

    fun goForward(tabId: String) {
        webViews[tabId]?.let { if (it.canGoForward()) it.goForward() }
    }

    fun reload(tabId: String) {
        webViews[tabId]?.reload()
    }

    fun stopLoading(tabId: String) {
        webViews[tabId]?.stopLoading()
    }

    /**
     * Hibernates an inactive tab: persists WebView history bundle, pauses & destroys native WebView
     * so RAM and CPU drop immediately while keeping the tab restorable on next tap.
     */
    fun hibernateTab(tabId: String): Bundle? {
        val wv = webViews.remove(tabId) ?: return null
        val bundle = Bundle()
        runCatching {
            wv.saveState(bundle)
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.onPause()
            wv.stopLoading()
            wv.destroy()
        }
        return bundle
    }

    fun closeTab(tabId: String, incognito: Boolean) {
        val wv = webViews.remove(tabId)
        if (wv != null) {
            runCatching {
                (wv.parent as? ViewGroup)?.removeView(wv)
                if (incognito) {
                    wv.clearCache(true)
                    wv.clearHistory()
                    wv.clearFormData()
                }
                wv.destroy()
            }
        }
        if (incognito && webViews.values.none { it.tag == "incognito" }) {
            CookieManager.getInstance().removeSessionCookies(null)
            WebStorage.getInstance().deleteAllData()
        }
    }

    fun extractReaderArticle(tabId: String, onResult: (ReaderArticle?) -> Unit) {
        val wv = webViews[tabId]
        if (wv == null) {
            onResult(null)
            return
        }
        val script = """
            (function() {
              try {
                var title = document.title || '';
                var h1 = document.querySelector('h1');
                if (h1 && h1.innerText.trim().length > 4) title = h1.innerText.trim();
                var metaAuthor = document.querySelector('meta[name="author"]');
                var byline = metaAuthor ? (metaAuthor.content || '') : '';
                var site = window.location.hostname || '';
                var root = document.querySelector('article, main, [role="main"]') || document.body;
                var nodes = root ? root.querySelectorAll('p, h2, h3, blockquote, li') : [];
                var paras = [];
                for (var i = 0; i < nodes.length && paras.length < 120; i++) {
                  var txt = (nodes[i].innerText || '').trim();
                  if (txt.length > 28) paras.push(txt);
                }
                if (paras.length === 0 && document.body) {
                  var raw = (document.body.innerText || '').split('\n');
                  for (var j = 0; j < raw.length && paras.length < 80; j++) {
                    var line = raw[j].trim();
                    if (line.length > 32) paras.push(line);
                  }
                }
                return JSON.stringify({ title: title, byline: byline, site: site, paragraphs: paras });
              } catch (e) {
                return '';
              }
            })();
        """.trimIndent()

        wv.evaluateJavascript(script) { raw ->
            try {
                val unquoted = JSONObject("{\"v\":$raw}").optString("v", "")
                if (unquoted.isBlank()) {
                    onResult(null)
                    return@evaluateJavascript
                }
                val json = JSONObject(unquoted)
                val parasJson = json.optJSONArray("paragraphs")
                val paragraphs = buildList {
                    if (parasJson != null) {
                        for (i in 0 until parasJson.length()) {
                            val item = parasJson.optString(i).trim()
                            if (item.isNotEmpty()) add(item)
                        }
                    }
                }
                val wordCount = paragraphs.sumOf { it.split(Regex("\\s+")).size }
                val mins = (wordCount / 180).coerceAtLeast(1)
                onResult(
                    ReaderArticle(
                        title = json.optString("title", "Reader View").ifBlank { "Reader View" },
                        byline = json.optString("byline", ""),
                        siteName = json.optString("site", ""),
                        paragraphs = paragraphs,
                        readingMinutes = mins
                    )
                )
            } catch (_: Exception) {
                onResult(null)
            }
        }
    }

    fun sampleTelemetry(tabs: List<BrowserTab>): SystemTelemetry {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalMb = (memInfo.totalMem / (1024 * 1024)).toInt().coerceAtLeast(1)
        val availMb = (memInfo.availMem / (1024 * 1024)).toInt().coerceAtLeast(0)
        val usedMb = (totalMb - availMb).coerceAtLeast(0)
        val nativeHeapMb = ((Debug.getNativeHeapAllocatedSize() + Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024)).toInt()
        val sleepingCount = tabs.count { it.sleeping }
        val activeCount = webViews.size.coerceAtLeast(1)
        val totalBlocked = tabs.sumOf { it.blockedCount }
        val cpuEstimate = ((activeCount * 7) + (tabs.count { it.loading } * 18)).coerceIn(4, 92)

        return SystemTelemetry(
            usedRamMb = usedMb,
            totalRamMb = totalMb,
            appHeapMb = nativeHeapMb.coerceAtLeast(18),
            sleepingTabCount = sleepingCount,
            estimatedSavedMb = sleepingCount * 48,
            trackersBlockedTotal = totalBlocked,
            cpuLoadPercent = cpuEstimate
        )
    }

    fun destroyAll() {
        webViews.values.forEach { wv ->
            runCatching {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
        }
        webViews.clear()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(tab: BrowserTab): WebView {
        val wv = WebView(context).apply {
            tag = if (tab.incognito) "incognito" else "standard"
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        applyPrivacySettings(wv, tab.incognito)

        wv.setDownloadListener(DownloadListener { url, _, contentDisposition, mimetype, _ ->
            if (!url.isNullOrBlank()) {
                callbacks.onDownloadRequested(url, contentDisposition, mimetype)
            }
        })

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                callbacks.onProgressChanged(tab.id, newProgress, view?.title ?: tab.title)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onProgressChanged(tab.id, view?.progress ?: 100, title)
                }
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                if (scheme == "http" && currentProfile.httpsOnlyEnabled) {
                    val upgraded = uri.buildUpon().scheme("https").build().toString()
                    view?.loadUrl(upgraded)
                    return true
                }
                if (scheme != "http" && scheme != "https" && scheme != "about") {
                    return true
                }
                return false
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val url = request?.url ?: return null
                if (currentProfile.adBlockEnabled && isTrackerHost(url.host)) {
                    callbacks.onTrackerBlocked(tab.id)
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(emptyResponseBytes))
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!url.isNullOrBlank()) {
                    callbacks.onPageStarted(tab.id, url)
                }
                if (view != null && currentProfile.webRtcBlockEnabled) {
                    view.evaluateJavascript(WEB_RTC_SHIELD_JS, null)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view == null) return
                val resolvedUrl = url ?: view.url ?: tab.url
                val resolvedTitle = view.title?.takeIf { it.isNotBlank() } ?: resolvedUrl
                callbacks.onPageFinished(
                    tab.id,
                    resolvedUrl,
                    resolvedTitle,
                    view.canGoBack(),
                    view.canGoForward()
                )
                if (currentProfile.webRtcBlockEnabled) {
                    view.evaluateJavascript(WEB_RTC_SHIELD_JS, null)
                }
                if (currentProfile.injectFontToWeb) {
                    val fontChoice = AppFontChoice.fromRaw(currentProfile.appFont)
                    view.evaluateJavascript(buildFontInjectionJs(fontChoice), null)
                }
                val host = runCatching { Uri.parse(resolvedUrl).host.orEmpty() }.getOrDefault("")
                activeExtensions.forEach { ext ->
                    if (ext.matchHost == "*" || host.contains(ext.matchHost, ignoreCase = true)) {
                        val wrapped = "try { ${ext.scriptBody} } catch(e) {}"
                        view.evaluateJavascript(wrapped, null)
                    }
                }
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                if (request?.isForMainFrame == true && errorResponse != null) {
                    val code = errorResponse.statusCode
                    if (code == 405 || code >= 400) {
                        callbacks.onHttpError(
                            tab.id,
                            code,
                            errorResponse.reasonPhrase ?: "HTTP Error $code",
                            request.url?.toString().orEmpty()
                        )
                    }
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true && error != null) {
                    callbacks.onHttpError(
                        tab.id,
                        error.errorCode,
                        error.description?.toString() ?: "Connection error",
                        request.url?.toString().orEmpty()
                    )
                }
            }
        }

        return wv
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applyPrivacySettings(wv: WebView, incognito: Boolean) {
        val settings = wv.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = !incognito
        settings.databaseEnabled = !incognito
        settings.loadsImagesAutomatically = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.setSupportZoom(true)
        settings.mediaPlaybackRequiresUserGesture = false
        settings.mixedContentMode = if (currentProfile.httpsOnlyEnabled) {
            WebSettings.MIXED_CONTENT_NEVER_ALLOW
        } else {
            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        settings.cacheMode = if (incognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        settings.setGeolocationEnabled(false)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(!incognito)
        cookieManager.setAcceptThirdPartyCookies(wv, !incognito && !currentProfile.dnsLeakProtection)
    }

    private fun isTrackerHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val lower = host.lowercase()
        if (trackerHosts.contains(lower)) return true
        return trackerHosts.any { lower.endsWith(".$it") }
    }

    private fun buildFontInjectionJs(fontChoice: AppFontChoice): String {
        val cssStack = fontChoice.cssStack.replace("'", "\\'")
        return """
            (function() {
              try {
                var id = 'kai-font-override';
                var el = document.getElementById(id);
                if (!el) {
                  el = document.createElement('style');
                  el.id = id;
                  document.head.appendChild(el);
                }
                el.textContent = 'body, p, span, div, a, li, input, textarea, button, h1, h2, h3, h4 { font-family: $cssStack !important; }';
              } catch(e) {}
            })();
        """.trimIndent()
    }

    companion object {
        private const val WEB_RTC_SHIELD_JS = """
            (function() {
              try {
                var noop = function() { throw new Error('WebRTC disabled by Kai Leak Shield'); };
                Object.defineProperty(window, 'RTCPeerConnection', { value: noop, configurable: false });
                Object.defineProperty(window, 'webkitRTCPeerConnection', { value: noop, configurable: false });
                Object.defineProperty(window, 'mozRTCPeerConnection', { value: noop, configurable: false });
              } catch(e) {}
            })();
        """

        fun resolveOmniboxInput(raw: String, engine: SearchEngine): Pair<String, String> {
            val trimmed = raw.trim()
            if (trimmed.isBlank() || trimmed == "kai://home") {
                return "kai://home" to ""
            }
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                return trimmed to ""
            }
            val looksLikeDomain = !trimmed.contains(" ") &&
                trimmed.contains(".") &&
                trimmed.substringAfterLast(".").length in 2..10
            if (looksLikeDomain) {
                return "https://$trimmed" to ""
            }
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            return engine.queryTemplate.replace("%s", encoded) to trimmed
        }
    }
}
