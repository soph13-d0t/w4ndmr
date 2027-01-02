package com.w4ndmr.app.browser

import android.annotation.SuppressLint
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.w4ndmr.app.AppContainer
import com.w4ndmr.app.browser.adblock.RequestInfo
import com.w4ndmr.app.browser.adblock.ResourceType
import com.w4ndmr.app.browser.adblock.ResourceTypeGuesser
import com.w4ndmr.app.browser.translate.PageTranslateScript
import com.w4ndmr.app.browser.translate.TranslationClient
import com.w4ndmr.app.browser.translate.TranslationLanguages
import com.w4ndmr.app.browser.userscripts.UserScriptRepository
import com.w4ndmr.app.data.db.UserScript
import com.w4ndmr.app.data.db.Bookmark
import com.w4ndmr.app.data.db.SiteSetting
import com.w4ndmr.app.data.net.DEFAULT_USER_AGENT
import com.w4ndmr.app.data.net.DESKTOP_USER_AGENT
import com.w4ndmr.app.data.net.DownloadSpec
import com.w4ndmr.app.data.net.FileNames
import com.w4ndmr.app.data.net.Http
import com.w4ndmr.app.data.net.MediaProbe
import com.w4ndmr.app.data.net.StreamProbe
import com.w4ndmr.app.data.net.StreamType
import com.w4ndmr.app.data.net.WebUrlPolicy
import com.w4ndmr.app.data.prefs.AppSettings
import com.w4ndmr.app.data.prefs.SettingsKeys
import com.w4ndmr.app.data.repo.Suggestion
import com.w4ndmr.app.util.isDownloadableUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream

private const val MAX_DETECTED = 50
private const val MEDIA_BRIDGE_NAME = "W4ndmrMedia"
private const val READER_HTML_SCRIPT =
    "(function(){return document.documentElement?document.documentElement.outerHTML:'';})()"
private const val READER_FONT_DEFAULT = 100
private const val READER_FONT_MIN = 70
private const val READER_FONT_MAX = 200

// WebMessageListener origin rules only accept a hostname, a "*.domain" pattern or an IP
// literal; a bare "*" is the documented "any origin" rule. Chromium rejects "https://*".
private val MEDIA_BRIDGE_ORIGINS = setOf("*")
private val EXTERNAL_SCHEMES = setOf("mailto", "tel", "sms", "geo", "market")

class BrowserViewModel(app: Application, private val container: AppContainer) : AndroidViewModel(app) {

    private val appContext: Context = app.applicationContext
    private val settings = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val bookmarks: StateFlow<List<Bookmark>> = container.library.bookmarks
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val swapDrawerSides: Boolean get() = settings.value.swapDrawerSides

    val tabs = mutableStateListOf<BrowserTab>()
    var activeTabId by mutableStateOf(0L)
        private set
    val activeTab: BrowserTab? get() = tabs.firstOrNull { it.id == activeTabId }

    var omniboxText by mutableStateOf("")
    var omniboxFocused by mutableStateOf(false)
    var suggestions by mutableStateOf<List<Suggestion>>(emptyList())
    var contextMenu by mutableStateOf<LinkContextMenu?>(null)
    val detectedMedia = mutableStateListOf<SniffedMedia>()
    var showMediaSheet by mutableStateOf(false)
    var captureMedia by mutableStateOf(true)
    private val probingStreams = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val probingFiles = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    var jsDialog by mutableStateOf<JsDialogState?>(null)
    var showFindBar by mutableStateOf(false)
    var findQuery by mutableStateOf("")
    var findMatches by mutableStateOf(0)
    var zoomPercent by mutableStateOf(100)
    var showZoomDialog by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    var desktopMode by mutableStateOf(false)
        private set
    var adBlockEnabled by mutableStateOf(true)
        private set
    private var forceZoomEnabled by mutableStateOf(false)
    private var darkModeInPages by mutableStateOf(false)
    private var thirdPartyCookiesBlocked by mutableStateOf(true)
    var siteSettingsDialog by mutableStateOf<SiteSettingsState?>(null)
    private var ruleIndex: Map<String, SiteSetting> = emptyMap()
    private var userScripts: List<UserScript> = emptyList()
    var translateBar by mutableStateOf<TranslateBar?>(null)
        private set
    var translating by mutableStateOf(false)
        private set
    var readerArticle by mutableStateOf<ReadingModeExtractor.Article?>(null)
    var readerFontPercent by mutableStateOf(READER_FONT_DEFAULT)
        private set

    private val translationClient = TranslationClient()
    private var translateNeverHosts: Set<String> = emptySet()

    private var nextTabId = 1L
    private var suggestJob: Job? = null

    init {
        desktopMode = settings.value.desktopMode
        captureMedia = settings.value.captureMedia
        adBlockEnabled = settings.value.adBlock
        forceZoomEnabled = settings.value.forceZoom
        darkModeInPages = settings.value.webViewDarkMode
        thirdPartyCookiesBlocked = settings.value.blockThirdPartyCookies
        container.adBlocker.enabled = settings.value.adBlock
        viewModelScope.launch {
            settings.collect { current ->
                val uaChanged = current.desktopMode != desktopMode
                val displayChanged = current.forceZoom != forceZoomEnabled ||
                    current.webViewDarkMode != darkModeInPages ||
                    current.blockThirdPartyCookies != thirdPartyCookiesBlocked
                desktopMode = current.desktopMode
                captureMedia = current.captureMedia
                adBlockEnabled = current.adBlock
                forceZoomEnabled = current.forceZoom
                darkModeInPages = current.webViewDarkMode
                thirdPartyCookiesBlocked = current.blockThirdPartyCookies
                if (!captureMedia) {
                    detectedMedia.clear()
                    showMediaSheet = false
                }
                container.adBlocker.enabled = current.adBlock
                if (uaChanged) {
                    tabs.forEach { tab -> applyUserAgent(tab, effectiveFor(tab.url.value)) }
                }
                if (displayChanged) {
                    tabs.forEach { tab -> applyDisplaySettings(tab.webView, current) }
                }
            }
        }
        viewModelScope.launch {
            container.siteSettings.settings.collect { rules ->
                ruleIndex = rules.associateBy { it.host }
            }
        }
        viewModelScope.launch { runCatching { container.adBlocker.ensureLoaded() } }
        viewModelScope.launch {
            container.userScripts.observe().collect { scripts -> userScripts = scripts }
        }
        viewModelScope.launch {
            val current = settings.first()
            if (tabs.isEmpty()) newTab(url = current.homepage, incognito = current.incognitoDefault)
        }
    }

    fun newTab(url: String? = null, incognito: Boolean = false, select: Boolean = true): BrowserTab {
        val tab = createTab(incognito)
        tabs.add(tab)
        if (select) selectTab(tab.id)
        val target = url ?: settings.value.homepage
        if (WebUrlPolicy.isHttpUrl(target)) {
            applySiteSettings(tab, target)
            tab.webView.loadUrl(target)
            omniboxText = target
        } else {
            message = "Only HTTP and HTTPS links are supported"
            omniboxText = ""
        }
        return tab
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createTab(incognito: Boolean): BrowserTab {
        val id = nextTabId++
        val webView = WebView(appContext)
        val tab = BrowserTab(id, webView, incognito)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            cacheMode = if (incognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            userAgentString = if (settings.value.desktopMode) DESKTOP_USER_AGENT else DEFAULT_USER_AGENT
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(webView.settings, true)
        }
        applyDisplaySettings(webView, settings.value)
        webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            runCatching {
                WebViewCompat.addWebMessageListener(
                    webView,
                    MEDIA_BRIDGE_NAME,
                    MEDIA_BRIDGE_ORIGINS,
                    object : WebViewCompat.WebMessageListener {
                        override fun onPostMessage(
                            view: WebView,
                            message: WebMessageCompat,
                            sourceOrigin: Uri,
                            isMainFrame: Boolean,
                            replyProxy: JavaScriptReplyProxy
                        ) {
                            handleMediaMessage(tab, sourceOrigin, isMainFrame, message.data ?: return)
                        }
                    }
                )
            }
        }
        webView.webViewClient = createWebViewClient(tab)
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                tab.progress.value = newProgress
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                tab.title.value = title?.takeIf { it.isNotBlank() } ?: tab.url.value.ifBlank { "New tab" }
            }

            override fun onJsAlert(view: WebView, url: String, message: String, result: JsResult): Boolean {
                jsDialog = JsDialogState(message, null, false, result)
                return true
            }

            override fun onJsConfirm(view: WebView, url: String, message: String, result: JsResult): Boolean {
                jsDialog = JsDialogState(message, null, true, result)
                return true
            }

            override fun onJsPrompt(
                view: WebView,
                url: String,
                message: String,
                defaultValue: String?,
                result: JsPromptResult
            ): Boolean {
                jsDialog = JsDialogState(message, defaultValue ?: "", true, result)
                return true
            }
        }
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            onDownloadDetected(tab, url, userAgent, contentDisposition, mimeType, contentLength)
        }
        webView.setOnLongClickListener { handleLongPress(webView) }
        webView.setFindListener { _, numberOfMatches, _ -> findMatches = numberOfMatches }
        return tab
    }

    private fun createWebViewClient(tab: BrowserTab): WebViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val scheme = request.url.scheme?.lowercase()
            if (scheme == "http" || scheme == "https") return false
            if (scheme == "magnet") {
                message = "Torrent/magnet downloads are not supported yet"
                return true
            }
            if (scheme !in EXTERNAL_SCHEMES) {
                message = "Unsupported link type"
                return true
            }
            return runCatching {
                appContext.startActivity(
                    Intent(Intent.ACTION_VIEW, request.url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            }.getOrDefault(true)
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val url = request.url.toString()
            val host = request.url.host.orEmpty()
            val accept = request.requestHeaders?.entries
                ?.firstOrNull { it.key.equals("Accept", ignoreCase = true) }?.value
            val resourceType = ResourceTypeGuesser.guess(url, request.isForMainFrame, accept)
            if (isAdBlocked(tab, RequestInfo(url, host, pageHostOf(tab, host), resourceType))) {
                return blockedResponse()
            }
            if (captureMedia) {
                StreamType.detect(url)?.let { detectStream(tab, url, it) }
            }
            if (request.isForMainFrame && isDownloadableUrl(url) && StreamType.detect(url) == null) {
                postSniff(tab, url, "download")
            }
            return null
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            tab.loading.value = true
            tab.progress.value = 0
            tab.url.value = url
            applySiteSettings(tab, url)
            if (WebUrlPolicy.isHttpUrl(url)) {
                omniboxText = url
                injectUserScripts(tab, view, url, "document-start")
            }
        }

        override fun onPageFinished(view: WebView, url: String) {
            tab.loading.value = false
            tab.url.value = url
            updateNavigation(tab)
            if (WebUrlPolicy.isHttpUrl(url)) omniboxText = url
            if (!tab.incognito && WebUrlPolicy.isHttpUrl(url)) {
                recordHistory(url, view.title ?: url)
            }
            if (WebUrlPolicy.isHttpUrl(url)) {
                injectMediaProbe(view)
                injectCosmeticFilters(tab, view, url)
                injectUserScripts(tab, view, url, "document-end")
                offerTranslation(view, url)
            }
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            tab.url.value = url
            updateNavigation(tab)
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) tab.loading.value = false
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            message = "Browser process stopped; tab closed"
            view.post { closeTab(tab.id) }
            return true
        }
    }

    private fun blockedResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    private fun updateNavigation(tab: BrowserTab) {
        tab.canGoBack.value = tab.webView.canGoBack()
        tab.canGoForward.value = tab.webView.canGoForward()
    }

    private fun handleLongPress(webView: WebView): Boolean {
        val result = webView.hitTestResult ?: return false
        val extra = result.extra
        return when (result.type) {
            WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                contextMenu = LinkContextMenu(linkUrl = extra, imageUrl = null, text = extra)
                true
            }
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                contextMenu = LinkContextMenu(linkUrl = extra, imageUrl = null, text = extra)
                true
            }
            WebView.HitTestResult.IMAGE_TYPE -> {
                contextMenu = LinkContextMenu(linkUrl = null, imageUrl = extra, text = null)
                true
            }
            else -> false
        }
    }

    private fun onDownloadDetected(
        tab: BrowserTab,
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long
    ) {
        if (!captureMedia) return
        val type = StreamType.detect(url)
        if (type != null) {
            detectStream(tab, url, type)
            return
        }
        viewModelScope.launch(Dispatchers.Main) {
            val name = FileNames.fromContentDisposition(contentDisposition) ?: FileNames.fromUrl(url)
            val media = SniffedMedia(
                url = url,
                pageUrl = tab.url.value,
                fileName = name,
                mimeType = mimeType,
                sizeBytes = contentLength.takeIf { it > 0 },
                kind = "download",
                userAgent = userAgent,
                cookies = cookiesFor(tab, url)
            )
            addDetected(media)
            if (media.sizeBytes == null || media.mimeType == null) probeDetected(media)
        }
    }

    private fun postSniff(
        tab: BrowserTab,
        url: String,
        kind: String,
        mimeType: String? = null,
        sizeBytes: Long? = null,
        resolution: String? = null,
        durationSeconds: Long? = null
    ) {
        if (!captureMedia || !WebUrlPolicy.isHttpUrl(url)) return
        viewModelScope.launch(Dispatchers.Main) {
            val media = SniffedMedia(
                url = url,
                pageUrl = tab.url.value,
                fileName = FileNames.fromUrl(url),
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                kind = kind,
                userAgent = tab.webView.settings.userAgentString,
                cookies = cookiesFor(tab, url),
                resolution = resolution,
                durationSeconds = durationSeconds
            )
            addDetected(media)
            if (media.sizeBytes == null || media.mimeType == null) probeDetected(media)
        }
    }

    private fun detectStream(tab: BrowserTab, url: String, type: StreamType) {
        if (!captureMedia) return
        val probeKey = "${type.name}|$url"
        viewModelScope.launch(Dispatchers.Main) {
            if (!probingStreams.add(probeKey)) return@launch
            try {
                val pageUrl = tab.url.value
                val userAgent = tab.webView.settings.userAgentString
                val cookies = cookiesFor(tab, url)
                val variants = StreamProbe.probe(
                    Http.client,
                    DownloadSpec(
                        url = url,
                        referer = pageUrl,
                        userAgent = userAgent,
                        cookies = cookies
                    ),
                    type
                )
                if (variants.isEmpty()) {
                    addDetected(
                        SniffedMedia(
                            url = url,
                            pageUrl = pageUrl,
                            fileName = if (type == StreamType.HLS) "HLS_video.ts" else "DASH_video.mp4",
                            mimeType = if (type == StreamType.HLS) "video/mp2t" else "video/mp4",
                            sizeBytes = null,
                            kind = "stream",
                            userAgent = userAgent,
                            cookies = cookies,
                            streamType = type.name
                        )
                    )
                } else {
                    variants.forEach { variant ->
                        addDetected(
                            SniffedMedia(
                                url = variant.url,
                                pageUrl = pageUrl,
                                fileName = variant.fileName,
                                mimeType = variant.mimeType,
                                sizeBytes = variant.estimatedBytes,
                                kind = "stream",
                                userAgent = userAgent,
                                cookies = cookiesFor(tab, variant.url) ?: cookies,
                                streamType = variant.type.name,
                                resolution = variant.resolution,
                                durationSeconds = variant.durationSeconds,
                                segmentCount = variant.segmentCount,
                                bandwidth = variant.bandwidth,
                                streamMeta = variant.streamMeta,
                                audioOnly = variant.audioOnly,
                                drm = variant.drm
                            )
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                message = error.message ?: "Stream probe failed"
            } finally {
                probingStreams.remove(probeKey)
            }
        }
    }

    private fun cookiesFor(tab: BrowserTab?, url: String): String? =
        if (tab?.incognito == true) null else CookieManager.getInstance().getCookie(url)

    private fun addDetected(media: SniffedMedia) {
        if (!captureMedia) return
        val existing = detectedMedia.indexOfFirst { it.key == media.key }
        if (existing >= 0) {
            val old = detectedMedia[existing]
            detectedMedia[existing] = old.copy(
                fileName = old.fileName ?: media.fileName,
                mimeType = old.mimeType ?: media.mimeType,
                sizeBytes = old.sizeBytes ?: media.sizeBytes,
                resolution = old.resolution ?: media.resolution,
                durationSeconds = old.durationSeconds ?: media.durationSeconds,
                segmentCount = old.segmentCount ?: media.segmentCount,
                bandwidth = old.bandwidth ?: media.bandwidth,
                streamMeta = old.streamMeta ?: media.streamMeta,
                audioOnly = old.audioOnly || media.audioOnly,
                drm = old.drm || media.drm
            )
        } else {
            if (detectedMedia.size >= MAX_DETECTED) detectedMedia.removeAt(0)
            detectedMedia.add(media)
        }
        showMediaSheet = true
    }

    private fun injectMediaProbe(view: WebView) {
        val script = """
            (function(){try{
              function report(u,w,h,d){
                if(!u||!window.W4ndmrMedia)return;
                try{
                  if(typeof window.W4ndmrMedia.postMessage==='function'){
                    window.W4ndmrMedia.postMessage(JSON.stringify({
                      url:u,width:w||0,height:h||0,duration:d||0
                    }));
                  }
                }catch(e){}
              }
              document.querySelectorAll('video,audio,source').forEach(function(el){
                var u=el.currentSrc||el.src;
                if(u){report(u,el.videoWidth||0,el.videoHeight||0,el.duration||0);}
              });
              try{
                performance.getEntriesByType('resource').forEach(function(e){
                  if(/\.(m3u8|mpd)(\?|${'$'})/i.test(e.name)){report(e.name,0,0,0);}
                });
              }catch(e){}
            }catch(e){}})();
        """.trimIndent()
        view.evaluateJavascript(script, null)
    }

    private fun handleMediaMessage(
        tab: BrowserTab,
        sourceOrigin: Uri,
        isMainFrame: Boolean,
        data: String
    ) {
        if (!isMainFrame || !captureMedia || data.length > 4096) return
        val source = sourceOrigin.toString()
        if (!source.startsWith("https://", ignoreCase = true)) return
        if (!MediaUrlPolicy.isSameOrigin(source, tab.url.value)) return
        val json = runCatching { JSONObject(data) }.getOrNull() ?: return
        handleMediaReport(
            tab = tab,
            sourceUrl = source,
            url = json.optString("url"),
            width = json.optInt("width", 0),
            height = json.optInt("height", 0),
            duration = json.optDouble("duration", 0.0)
        )
    }

    private fun handleMediaReport(
        tab: BrowserTab,
        sourceUrl: String,
        url: String,
        width: Int,
        height: Int,
        duration: Double
    ) {
        if (!captureMedia) return
        if (!MediaUrlPolicy.isAllowed(sourceUrl, url)) return
        val type = StreamType.detect(url)
        if (type != null) {
            detectStream(tab, url, type)
            return
        }
        if (!isDownloadableUrl(url)) return
        val resolution = if (width > 0 && height > 0) "${width}x$height" else null
        postSniff(
            tab,
            url,
            "media",
            resolution = resolution,
            durationSeconds = duration.toLong().takeIf { it > 0 }
        )
    }

    fun selectTab(id: Long) {
        val tab = tabs.firstOrNull { it.id == id } ?: return
        activeTabId = id
        if (tab.url.value.isNotBlank()) omniboxText = tab.url.value
        CookieManager.getInstance().setAcceptCookie(!tab.incognito)
        CookieManager.getInstance().setAcceptThirdPartyCookies(tab.webView, false)
        updateNavigation(tab)
        applyZoom()
    }

    fun closeTab(id: Long) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val tab = tabs.removeAt(index)
        runCatching { tab.webView.stopLoading() }
        tab.webView.post { runCatching { tab.webView.destroy() } }
        if (tabs.isEmpty()) {
            newTab(incognito = settings.value.incognitoDefault)
            return
        }
        if (activeTabId == id) selectTab(tabs[index.coerceAtMost(tabs.lastIndex)].id)
    }

    fun closeAllTabs() {
        val old = tabs.toList()
        tabs.clear()
        old.forEach { tab -> tab.webView.post { runCatching { tab.webView.destroy() } } }
        newTab(incognito = settings.value.incognitoDefault)
    }

    fun closeOtherTabs(id: Long) {
        val keep = tabs.firstOrNull { it.id == id } ?: return
        val removed = tabs.filter { it.id != id }
        tabs.retainAll(listOf(keep))
        removed.forEach { tab -> tab.webView.post { runCatching { tab.webView.destroy() } } }
        if (activeTabId != id) selectTab(id)
    }

    fun deleteBookmark(bookmark: Bookmark) {
        viewModelScope.launch {
            container.library.deleteBookmark(bookmark)
            message = "Bookmark deleted"
        }
    }

    fun onOmniboxChange(text: String) {
        omniboxText = text
        suggestJob?.cancel()
        if (text.isBlank()) {
            suggestions = emptyList()
            return
        }
        suggestJob = viewModelScope.launch {
            delay(150)
            suggestions = container.library.suggest(text)
        }
    }

    fun clearOmnibox() {
        omniboxText = ""
        suggestions = emptyList()
    }

    fun submitOmnibox(input: String) {
        val url = normalize(input)
        suggestions = emptyList()
        omniboxFocused = false
        loadUrl(url)
    }

    private fun looksLikeUrl(text: String): Boolean {
        if (text.contains("://")) return true
        if (text.startsWith("localhost")) return true
        if (Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?(/.*)?$").matches(text)) return true
        return Regex("^[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+(/\\S*)?$").matches(text)
    }

    fun normalize(input: String): String {
        val text = input.trim()
        if (text.isEmpty()) return settings.value.homepage
        if (looksLikeUrl(text)) {
            val candidate = if (text.contains("://")) text else "https://$text"
            return candidate.takeIf(WebUrlPolicy::isHttpUrl)
                ?: settings.value.searchEngine.searchUrl(text)
        }
        return settings.value.searchEngine.searchUrl(text)
    }

    fun loadUrl(url: String) {
        if (container.stubs.torrent.isMagnetLink(url)) {
            message = "Torrent/magnet downloads are not supported yet"
            return
        }
        if (!WebUrlPolicy.isHttpUrl(url)) {
            message = "Only HTTP and HTTPS links are supported"
            return
        }
        val tab = activeTab
        if (tab == null) {
            newTab(url = url)
            return
        }
        applySiteSettings(tab, url)
        tab.webView.loadUrl(url)
        omniboxText = url
    }

    fun goBack() {
        val tab = activeTab ?: return
        if (tab.webView.canGoBack()) tab.webView.goBack()
    }

    fun goForward() {
        val tab = activeTab ?: return
        if (tab.webView.canGoForward()) tab.webView.goForward()
    }

    fun reload() {
        val tab = activeTab ?: return
        applySiteSettings(tab, tab.url.value)
        tab.webView.reload()
    }

    fun stopLoading() {
        activeTab?.webView?.stopLoading()
    }

    fun reloadOrStop() {
        val tab = activeTab ?: return
        if (tab.loading.value) {
            tab.webView.stopLoading()
        } else {
            applySiteSettings(tab, tab.url.value)
            tab.webView.reload()
        }
    }

    fun goHome() {
        loadUrl(settings.value.homepage)
    }

    fun openExternalUrl(url: String) {
        if (WebUrlPolicy.isHttpUrl(url)) loadUrl(url)
    }

    fun toggleAdBlock() {
        val next = !adBlockEnabled
        adBlockEnabled = next
        container.adBlocker.enabled = next
        viewModelScope.launch {
            container.settings.put(SettingsKeys.adBlock, next)
        }
        message = if (next) "Ad blocking enabled" else "Ad blocking disabled"
    }

    fun toggleDesktopMode() {
        viewModelScope.launch {
            val next = !settings.value.desktopMode
            container.settings.put(SettingsKeys.desktopMode, next)
            tabs.forEach { tab ->
                tab.webView.settings.userAgentString =
                    if (next) DESKTOP_USER_AGENT else DEFAULT_USER_AGENT
            }
            activeTab?.webView?.reload()
            message = if (next) "Desktop mode enabled" else "Desktop mode disabled"
        }
    }

    private fun effectiveFor(url: String?): EffectiveSiteSettings = SiteSettingsPolicy.resolve(
        SiteSettingsPolicy.hostOf(url),
        ruleIndex,
        EffectiveSiteSettings(
            javaScript = true,
            images = true,
            desktopMode = desktopMode,
            adBlock = adBlockEnabled
        )
    )

    private fun applyUserAgent(tab: BrowserTab, effective: EffectiveSiteSettings) {
        val agent = if (effective.desktopMode) DESKTOP_USER_AGENT else DEFAULT_USER_AGENT
        runCatching {
            if (tab.webView.settings.userAgentString != agent) {
                tab.webView.settings.userAgentString = agent
            }
        }
    }

    private fun applyDisplaySettings(webView: WebView, current: AppSettings) {
        val zoom = BrowserDisplayPolicy.zoom(current.forceZoom)
        webView.settings.apply {
            useWideViewPort = zoom.useWideViewPort
            loadWithOverviewMode = zoom.loadWithOverviewMode
            setSupportZoom(zoom.supportZoom)
            builtInZoomControls = zoom.builtInZoomControls
            displayZoomControls = false
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(
            webView,
            BrowserDisplayPolicy.acceptThirdPartyCookies(current.blockThirdPartyCookies)
        )
        applyPageDarkMode(webView.settings, current.webViewDarkMode)
    }

    private fun applyPageDarkMode(webSettings: WebSettings, enabled: Boolean) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching { WebSettingsCompat.setAlgorithmicDarkeningAllowed(webSettings, enabled) }
            return
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            runCatching {
                WebSettingsCompat.setForceDark(
                    webSettings,
                    if (enabled) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
                )
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applySiteSettings(tab: BrowserTab, url: String) {
        val effective = effectiveFor(url)
        runCatching {
            val webSettings = tab.webView.settings
            if (webSettings.javaScriptEnabled != effective.javaScript) {
                webSettings.javaScriptEnabled = effective.javaScript
            }
            webSettings.blockNetworkImage = !effective.images
        }
        applyUserAgent(tab, effective)
    }

    private fun isAdBlocked(tab: BrowserTab, request: RequestInfo): Boolean {
        if (!adBlockEnabled) return false
        val page = tab.url.value.takeIf { it.isNotBlank() } ?: request.url
        if (!effectiveFor(page).adBlock) return false
        return container.adBlocker.shouldBlock(request)
    }

    private fun pageHostOf(tab: BrowserTab, fallback: String): String {
        val current = tab.url.value
        if (current.isBlank()) return fallback
        return Uri.parse(current).host ?: fallback
    }

    init {
        viewModelScope.launch {
            settings.collect { current ->
                translateNeverHosts = current.translateNever
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet()
            }
        }
    }

    /** Offers translation when the page language differs from the device language. */
    private fun offerTranslation(view: WebView, url: String) {
        val host = runCatching { java.net.URI(url).host }.getOrNull() ?: return
        val target = TranslationLanguages.target()
        if (host in translateNeverHosts) {
            translateBar = null
            return
        }
        view.evaluateJavascript(PageTranslateScript.DETECT_LANGUAGE) { raw ->
            val detected = TranslationLanguages.normalize(raw)
            translateBar = if (detected == null || detected == target) null
            else TranslateBar(host = host, source = detected, target = target)
        }
    }

    fun dismissTranslateBar() {
        translateBar = null
    }

    fun neverTranslateCurrentSite() {
        val bar = translateBar ?: return
        translateBar = null
        viewModelScope.launch {
            val updated = (translateNeverHosts + bar.host).sorted().joinToString(",")
            container.settings.put(com.w4ndmr.app.data.prefs.SettingsKeys.translateNever, updated)
            message = "Translation disabled for ${bar.host}"
        }
    }

    /** Translates the visible text blocks of the current page in place. */
    fun translatePage() {
        val bar = translateBar ?: return
        val view = activeTab?.webView ?: return
        if (translating) return
        translating = true
        view.evaluateJavascript(PageTranslateScript.collect) { raw ->
            val blocks = runCatching {
                val array = org.json.JSONArray(unescapeJavascript(raw))
                (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
            }.getOrDefault(emptyList())
            if (blocks.isEmpty()) {
                translating = false
                message = "Nothing to translate on this page"
                return@evaluateJavascript
            }
            viewModelScope.launch {
                val translated = blocks.map { block ->
                    translationClient.translate(block, bar.target, bar.source) ?: ""
                }
                view.evaluateJavascript(PageTranslateScript.apply(translated), null)
                translating = false
                translateBar = null
                val target = TranslationLanguages.label(bar.target)
                message = if (translated.any { it.isNotBlank() }) "Translated to $target"
                else "Translation failed"
            }
        }
    }

    private fun unescapeJavascript(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("\"")) return trimmed
        return runCatching {
            org.json.JSONArray("[$trimmed]").optString(0)
        }.getOrDefault(trimmed)
    }

    /** Runs user scripts that asked for [runAt] on this page. */
    private fun injectUserScripts(tab: BrowserTab, view: WebView, url: String, runAt: String) {
        if (!WebUrlPolicy.isHttpUrl(url)) return
        val matching = UserScriptRepository.scriptsFor(userScripts, url)
            .filter { it.runAt == runAt }
        matching.forEach { script ->
            view.evaluateJavascript(userScriptWrapper(script.code), null)
        }
    }

    private fun userScriptWrapper(code: String): String =
        "(function(){try{\n$code\n}catch(e){console.error('w4ndmr userscript',e);}})();"

    /** Applies element hiding and scriptlets for the page that just finished loading. */
    private fun injectCosmeticFilters(tab: BrowserTab, view: WebView, url: String) {
        if (!adBlockEnabled || !effectiveFor(url).adBlock) return
        val host = SiteSettingsPolicy.hostOf(url) ?: return
        val pageRequest = RequestInfo(url, host, host, ResourceType.DOCUMENT)
        if (container.adBlocker.cosmeticDisabled(pageRequest)) return
        container.adBlocker.cosmeticCss(host)?.let { css ->
            view.evaluateJavascript(cosmeticScript(css), null)
        }
        container.adBlocker.scriptletScript(host)?.let { js ->
            view.evaluateJavascript(js, null)
        }
    }

    private fun cosmeticScript(css: String): String = """
        (function(){try{
          var id='w4ndmr-cosmetic';
          var node=document.getElementById(id);
          if(!node){node=document.createElement('style');node.id=id;
            (document.head||document.documentElement).appendChild(node);}
          node.textContent=${JSONObject.quote(css)};
        }catch(e){}})();
    """.trimIndent()

    fun openSiteSettings() {
        val url = activeTab?.url?.value.orEmpty()
        val host = SiteSettingsPolicy.hostOf(url)
        if (host == null) {
            message = "Site settings are not available on this page"
            return
        }
        siteSettingsDialog = SiteSettingsState(
            host = host,
            effective = effectiveFor(url),
            overridden = ruleIndex.containsKey(host)
        )
    }

    fun dismissSiteSettings() {
        siteSettingsDialog = null
    }

    fun setSiteJavaScript(enabled: Boolean) = updateSiteRule { it.copy(javaScript = enabled) }

    fun setSiteImages(enabled: Boolean) = updateSiteRule { it.copy(images = enabled) }

    fun setSiteDesktopMode(enabled: Boolean) = updateSiteRule { it.copy(desktopMode = enabled) }

    fun setSiteAdBlock(enabled: Boolean) = updateSiteRule { it.copy(adBlock = enabled) }

    private fun updateSiteRule(transform: (SiteSetting) -> SiteSetting) {
        val dialog = siteSettingsDialog ?: return
        val current = ruleIndex[dialog.host] ?: SiteSetting(host = dialog.host)
        val updated = transform(current).copy(host = dialog.host, updatedAt = System.currentTimeMillis())
        ruleIndex = ruleIndex + (dialog.host to updated)
        siteSettingsDialog = dialog.copy(effective = effectiveFor(dialog.host), overridden = true)
        reloadWithSiteSettings(dialog.host)
        viewModelScope.launch { container.siteSettings.upsert(updated) }
    }

    fun resetSiteSettings() {
        val dialog = siteSettingsDialog ?: return
        ruleIndex = ruleIndex - dialog.host
        siteSettingsDialog = dialog.copy(effective = effectiveFor(dialog.host), overridden = false)
        reloadWithSiteSettings(dialog.host)
        viewModelScope.launch { container.siteSettings.delete(dialog.host) }
    }

    private fun reloadWithSiteSettings(host: String) {
        val tab = activeTab ?: return
        applySiteSettings(tab, "https://$host")
        tab.webView.reload()
    }

    fun openReadingMode() {
        val tab = activeTab ?: return
        tab.webView.evaluateJavascript(READER_HTML_SCRIPT) { result ->
            val html = runCatching { JSONTokener(result).nextValue() as? String }.getOrNull()
            val article = ReadingModeExtractor.extract(html, tab.webView.title.orEmpty())
            if (article == null) {
                message = "No readable article found on this page"
            } else {
                readerArticle = article
                readerFontPercent = READER_FONT_DEFAULT
            }
        }
    }

    fun closeReader() {
        readerArticle = null
    }

    fun readerFontUp() {
        readerFontPercent = (readerFontPercent + 10).coerceAtMost(READER_FONT_MAX)
    }

    fun readerFontDown() {
        readerFontPercent = (readerFontPercent - 10).coerceAtLeast(READER_FONT_MIN)
    }

    fun showFindBar() {
        showFindBar = true
    }

    fun updateFindQuery(query: String) {
        findQuery = query
        if (query.isBlank()) {
            activeTab?.webView?.clearMatches()
            findMatches = 0
        } else {
            activeTab?.webView?.findAllAsync(query)
        }
    }

    fun findNext() {
        if (findQuery.isNotBlank()) activeTab?.webView?.findNext(true)
    }

    fun findPrevious() {
        if (findQuery.isNotBlank()) activeTab?.webView?.findNext(false)
    }

    fun closeFindBar() {
        activeTab?.webView?.clearMatches()
        showFindBar = false
        findQuery = ""
        findMatches = 0
    }

    fun openZoomDialog() {
        showZoomDialog = true
    }

    fun closeZoomDialog() {
        showZoomDialog = false
    }

    fun setZoom(percent: Int) {
        zoomPercent = percent.coerceIn(50, 200)
        applyZoom()
    }

    fun zoomIn() = setZoom(zoomPercent + 10)

    fun zoomOut() = setZoom(zoomPercent - 10)

    private fun applyZoom() {
        activeTab?.webView?.settings?.textZoom = zoomPercent
    }

    fun addCurrentBookmark(folder: String = "") {
        val tab = activeTab ?: return
        val url = tab.url.value
        if (!WebUrlPolicy.isHttpUrl(url)) {
            message = "Nothing to bookmark yet"
            return
        }
        viewModelScope.launch {
            container.library.addBookmark(tab.title.value, url, folder)
            message = "Bookmark added"
        }
    }

    fun downloadLink(url: String, mimeType: String? = null) {
        if (container.stubs.torrent.isMagnetLink(url)) {
            message = "Torrent/magnet downloads are not supported yet"
            return
        }
        if (!WebUrlPolicy.isHttpUrl(url)) {
            message = "Unsupported link"
            return
        }
        StreamType.detect(url)?.let { type ->
            activeTab?.let { detectStream(it, url, type) }
            contextMenu = null
            return
        }
        val tab = activeTab
        viewModelScope.launch {
            runCatching {
                container.downloadEngine.enqueue(
                    DownloadSpec(
                        url = url,
                        fileName = FileNames.fromUrl(url),
                        mimeType = mimeType,
                        referer = tab?.url?.value,
                        userAgent = tab?.webView?.settings?.userAgentString ?: DEFAULT_USER_AGENT,
                        cookies = cookiesFor(tab, url)
                    )
                )
            }.onSuccess {
                message = "Download queued"
            }.onFailure { error ->
                if (error is CancellationException) throw error
                message = error.message?.takeIf { it.isNotBlank() } ?: "Download could not be queued"
            }
            contextMenu = null
        }
    }

    fun openMediaSheet() {
        showMediaSheet = true
    }

    fun dismissMediaSheet() {
        showMediaSheet = false
    }

    fun clearDetectedMedia() {
        detectedMedia.clear()
        probingStreams.clear()
        probingFiles.clear()
        showMediaSheet = false
    }

    fun downloadDetected(items: List<SniffedMedia>) {
        if (items.isEmpty()) {
            message = "Select at least one file"
            return
        }
        viewModelScope.launch {
            val blockedDrm = items.filter { it.drm }
            val downloadable = items.filterNot { it.drm }
            if (downloadable.isEmpty()) {
                message = "DRM-protected streams are playback-only"
                return@launch
            }

            val queuedMedia = mutableListOf<SniffedMedia>()
            var queuedCount = 0
            val failures = mutableListOf<String>()
            buildDownloadSpecs(downloadable).forEach { queued ->
                runCatching {
                    container.downloadEngine.enqueue(queued.spec)
                }.onSuccess {
                    queuedCount++
                    queuedMedia += queued.media
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    failures += (error.message ?: "Unknown error")
                }
            }
            detectedMedia.removeAll(queuedMedia)
            if (detectedMedia.isEmpty()) showMediaSheet = false
            val base = if (failures.isEmpty()) {
                "Queued $queuedCount download(s)"
            } else if (failures.size == 1) {
                "Queued $queuedCount; ${failures.first()}"
            } else {
                "Queued $queuedCount; ${failures.size} failed: ${failures.first()}"
            }
            message = if (blockedDrm.isEmpty()) {
                base
            } else {
                "$base; ${blockedDrm.size} DRM item(s) skipped"
            }
        }
    }

    private data class QueuedDownload(val spec: DownloadSpec, val media: List<SniffedMedia>)

    private fun buildDownloadSpecs(items: List<SniffedMedia>): List<QueuedDownload> {
        val result = mutableListOf<QueuedDownload>()
        val consumed = mutableSetOf<String>()
        items.groupBy { it.pageUrl to it.streamType }.values.forEach { group ->
            val videos = group.filter { it.kind == "stream" && !it.audioOnly }
            val audios = group.filter { it.kind == "stream" && it.audioOnly }
            val audio = audios.maxByOrNull { it.bandwidth ?: 0L }
            if (videos.isNotEmpty() && audio != null) {
                videos.forEach { video ->
                    val spec = muxSpec(video, audio)
                    if (spec != null) {
                        result += QueuedDownload(spec, listOf(video, audio))
                        consumed += video.key
                        consumed += audio.key
                    }
                }
            }
        }
        items.filterNot { it.key in consumed }.forEach { media ->
            result += QueuedDownload(individualSpec(media), listOf(media))
        }
        return result
    }

    private fun muxSpec(video: SniffedMedia, audio: SniffedMedia): DownloadSpec? {
        val type = StreamType.from(video.streamType)
        if (type == StreamType.FILE) return null
        val meta = runCatching { JSONObject(video.streamMeta ?: "{}") }.getOrElse { JSONObject() }
        meta.put("mux", true)
        if (type == StreamType.DASH) {
            val audioId = runCatching {
                JSONObject(audio.streamMeta ?: "{}").optString("representationId")
            }.getOrNull()
            if (audioId.isNullOrBlank()) return null
            meta.put("audioRepresentationId", audioId)
        } else {
            meta.put("audioUrl", audio.url)
        }
        val fileName = (video.fileName?.substringBeforeLast('.') ?: "stream") + ".mp4"
        return DownloadSpec(
            url = video.url,
            fileName = fileName,
            mimeType = "video/mp4",
            referer = video.pageUrl,
            userAgent = video.userAgent ?: audio.userAgent,
            cookies = video.cookies ?: audio.cookies,
            streamType = type,
            streamMeta = meta.toString(),
            totalBytes = listOfNotNull(video.sizeBytes, audio.sizeBytes)
                .takeIf { it.isNotEmpty() }
                ?.sum()
                ?.takeIf { it > 0 }
        )
    }

    private fun individualSpec(media: SniffedMedia) = DownloadSpec(
        url = media.url,
        fileName = media.fileName ?: FileNames.fromUrl(media.url),
        mimeType = media.mimeType,
        referer = media.pageUrl,
        userAgent = media.userAgent ?: DEFAULT_USER_AGENT,
        cookies = media.cookies,
        streamType = StreamType.from(media.streamType),
        streamMeta = media.streamMeta,
        totalBytes = media.sizeBytes
    )

    fun toggleCaptureMedia(enabled: Boolean) {
        captureMedia = enabled
        viewModelScope.launch {
            container.settings.put(SettingsKeys.captureMedia, enabled)
        }
        if (!enabled) {
            detectedMedia.clear()
            probingStreams.clear()
            probingFiles.clear()
            showMediaSheet = false
        }
    }

    fun probeDetected(media: SniffedMedia) {
        if (media.streamType != "FILE") return
        if (media.sizeBytes != null && media.mimeType != null) return
        val probeKey = media.url
        if (!probingFiles.add(probeKey)) return
        viewModelScope.launch {
            try {
                val probe = runCatching {
                    MediaProbe.probe(
                        Http.client,
                        DownloadSpec(
                            url = media.url,
                            referer = media.pageUrl,
                            userAgent = media.userAgent,
                            cookies = media.cookies
                        )
                    )
                }.getOrElse { error ->
                    if (error is CancellationException) throw error
                    message = error.message ?: "Media probe failed"
                    return@launch
                }
                val index = detectedMedia.indexOfFirst { it.key == media.key }
                if (index >= 0) {
                    val current = detectedMedia[index]
                    detectedMedia[index] = current.copy(
                        fileName = current.fileName ?: probe.fileName,
                        mimeType = current.mimeType ?: probe.mimeType,
                        sizeBytes = current.sizeBytes ?: probe.totalBytes.takeIf { it > 0 }
                    )
                }
            } finally {
                probingFiles.remove(probeKey)
            }
        }
    }

    fun copyText(text: String) {
        val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("w4ndmr", text))
        message = "Copied to clipboard"
    }

    fun shareText(text: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(Intent.createChooser(intent, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun dismissContextMenu() {
        contextMenu = null
    }

    fun confirmJsDialog(value: String?) {
        val dialog = jsDialog ?: return
        when (val result = dialog.result) {
            is JsPromptResult -> result.confirm(value ?: "")
            else -> result.confirm()
        }
        jsDialog = null
    }

    fun cancelJsDialog() {
        jsDialog?.result?.cancel()
        jsDialog = null
    }

    fun clearBrowsingData(targets: Set<ExitCleanup.Target>) {
        if (targets.isEmpty()) return
        tabs.forEach { tab ->
            runCatching {
                if (ExitCleanup.Target.CACHE in targets) tab.webView.clearCache(true)
                if (ExitCleanup.Target.HISTORY in targets) tab.webView.clearHistory()
                if (ExitCleanup.Target.STORAGE in targets) tab.webView.clearFormData()
            }
        }
        if (ExitCleanup.Target.COOKIES in targets) {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            }
        }
        if (ExitCleanup.Target.STORAGE in targets) {
            runCatching { WebStorage.getInstance().deleteAllData() }
        }
    }

    fun consumeMessage() {
        message = null
    }

    private fun recordHistory(url: String, title: String) {
        viewModelScope.launch {
            container.library.recordVisit(url, title)
        }
    }

    override fun onCleared() {
        tabs.forEach { runCatching { it.webView.destroy() } }
        tabs.clear()
        super.onCleared()
    }
}
