package com.example

import android.app.Application
import android.graphics.Bitmap
import android.net.http.SslError
import android.view.View
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.SslErrorHandler
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.URLUtil
import android.net.Uri
import android.app.DownloadManager
import android.os.Environment
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import java.net.URLEncoder
import java.util.UUID

data class HttpAuthRequest(
    val tabId: String,
    val host: String,
    val realm: String,
    val handler: HttpAuthHandler
)

data class TabState(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "",
    val title: String = "Новая вкладка",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val zoomPercent: Int = 100,
    val isTranslationBarClosed: Boolean = false
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("browser_settings", android.content.Context.MODE_PRIVATE)

    private val _homePage = MutableStateFlow(sharedPrefs.getString("home_page", "http://10.1.0.145") ?: "http://10.1.0.145")
    val homePage: StateFlow<String> = _homePage.asStateFlow()

    private val _updateUrl = MutableStateFlow(sharedPrefs.getString("update_url", "http://10.1.0.145/update.apk") ?: "http://10.1.0.145/update.apk")
    val updateUrl: StateFlow<String> = _updateUrl.asStateFlow()

    private val _updateProgress = MutableStateFlow<Int?>(null)
    val updateProgress: StateFlow<Int?> = _updateProgress.asStateFlow()

    private val _settingsPassword = MutableStateFlow(sharedPrefs.getString("settings_password", "symbol") ?: "symbol")
    val settingsPassword: StateFlow<String> = _settingsPassword.asStateFlow()

    private val _isSettingsUnlocked = MutableStateFlow(false)
    val isSettingsUnlocked: StateFlow<Boolean> = _isSettingsUnlocked.asStateFlow()

    fun setSettingsPassword(password: String) {
        val trimmed = password.trim()
        sharedPrefs.edit().putString("settings_password", trimmed).apply()
        _settingsPassword.value = trimmed
    }

    fun unlockSettings() {
        _isSettingsUnlocked.value = true
    }

    fun lockSettings() {
        _isSettingsUnlocked.value = false
    }

    private val _themeMode = MutableStateFlow(sharedPrefs.getString("app_theme", "system") ?: "system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    fun setThemeMode(mode: String) {
        sharedPrefs.edit().putString("app_theme", mode).apply()
        _themeMode.value = mode
    }

    private val _tabs = MutableStateFlow<List<TabState>>(emptyList())
    val tabs: StateFlow<List<TabState>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow<String?>(null)
    val activeTabId: StateFlow<String?> = _activeTabId.asStateFlow()

    private val _httpAuthRequest = MutableStateFlow<HttpAuthRequest?>(null)
    val httpAuthRequest: StateFlow<HttpAuthRequest?> = _httpAuthRequest.asStateFlow()

    private val _translationTargetLanguage = MutableStateFlow("hi")
    val translationTargetLanguage: StateFlow<String> = _translationTargetLanguage.asStateFlow()

    private val _isTranslationModeActive = MutableStateFlow(false)
    val isTranslationModeActive: StateFlow<Boolean> = _isTranslationModeActive.asStateFlow()

    fun triggerHttpAuth(tabId: String, host: String, realm: String, handler: HttpAuthHandler) {
        _httpAuthRequest.value = HttpAuthRequest(tabId, host, realm, handler)
    }

    fun clearHttpAuth() {
        _httpAuthRequest.value = null
    }

    // Map to hold instantiated WebView objects so we don't recreate them and lose state
    private val webViewMap = mutableMapOf<String, WebView>()

    init {
        // Set default home page if not configured yet
        if (!sharedPrefs.contains("home_page")) {
            sharedPrefs.edit().putString("home_page", "http://10.1.0.145").apply()
        }

        // Auto-clean on cold boot if previous session was not cleanly closed via trash bin
        val cleanExit = sharedPrefs.getBoolean("clean_exit", false)
        if (!cleanExit) {
            clearAllSessionDataOnly()
        }
        // Mark clean_exit = false for current running session
        sharedPrefs.edit().putBoolean("clean_exit", false).apply()
        
        // Open a default new tab
        addNewTab()
    }

    /**
     * Gets or creates a WebView for a specific tab ID
     */
    fun getOrCreateWebView(tabId: String): WebView {
        webViewMap[tabId]?.let { return it }
        
        val webView = createNewWebView(tabId)
        webViewMap[tabId] = webView
        return webView
    }

    private fun createNewWebView(tabId: String): WebView {
        val context = getApplication<Application>().applicationContext
        return WebView(context).apply {
            // High privacy: strict no-autofill and no suggestions
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = false
                cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
                
                // Allow mixed HTTP/HTTPS and local file/content access for intranet
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                allowFileAccess = true
                allowContentAccess = true
                
                // Block tracking and credential storage
                savePassword = false
                saveFormData = false
                setGeolocationEnabled(false)
                
                // Optimized viewports
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false

                // Apply initial zoom
                textZoom = _tabs.value.find { it.id == tabId }?.zoomPercent ?: 100
            }

            // Block third-party cookies for high-standard anti-tracking
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                    return false
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    val currentTab = _tabs.value.find { it.id == tabId }
                    if (currentTab?.url?.lowercase()?.startsWith("bgbrowser://settings") == true) {
                        return
                    }
                    updateTab(tabId) {
                        it.copy(
                            url = url ?: "",
                            isLoading = true,
                            progress = 10,
                            canGoBack = canGoBack(),
                            canGoForward = canGoForward()
                        )
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    val currentTab = _tabs.value.find { it.id == tabId }
                    if (currentTab?.url?.lowercase()?.startsWith("bgbrowser://settings") == true) {
                        return
                    }
                    updateTab(tabId) {
                        it.copy(
                            url = url ?: "",
                            title = view?.title ?: "Новая вкладка",
                            isLoading = false,
                            progress = 100,
                            canGoBack = canGoBack(),
                            canGoForward = canGoForward()
                        )
                    }
                    if (_isTranslationModeActive.value && url != null && isTranslatableUrl(url)) {
                        injectTranslationIfActive(view)
                    }
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    val currentTab = _tabs.value.find { it.id == tabId }
                    if (currentTab?.url?.lowercase()?.startsWith("bgbrowser://settings") == true) {
                        return
                    }
                    updateTab(tabId) {
                        it.copy(
                            url = url ?: "",
                            canGoBack = canGoBack(),
                            canGoForward = canGoForward()
                        )
                    }
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?
                ) {
                    // Automatically proceed with self-signed SSL certs for local servers/intranets
                    handler?.proceed()
                }

                override fun onReceivedHttpAuthRequest(
                    view: WebView?,
                    handler: HttpAuthHandler?,
                    host: String?,
                    realm: String?
                ) {
                    if (handler != null) {
                        triggerHttpAuth(tabId, host ?: "", realm ?: "", handler)
                    } else {
                        super.onReceivedHttpAuthRequest(view, handler, host, realm)
                    }
                }
            }

            setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                try {
                    val uri = Uri.parse(url)
                    val request = DownloadManager.Request(uri).apply {
                        setMimeType(mimetype)
                        val cookies = CookieManager.getInstance().getCookie(url)
                        addRequestHeader("Cookie", cookies)
                        addRequestHeader("User-Agent", userAgent)
                        setDescription("Скачивание файла...")
                        val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                        setTitle(fileName)
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    }
                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    dm.enqueue(request)
                    Toast.makeText(context, "Скачивание началось: ${URLUtil.guessFileName(url, contentDisposition, mimetype)}", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    e.printStackTrace()
                    Toast.makeText(context, "Ошибка скачивания: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    super.onProgressChanged(view, newProgress)
                    val currentTab = _tabs.value.find { it.id == tabId }
                    if (currentTab?.url?.lowercase()?.startsWith("bgbrowser://settings") == true) {
                        return
                    }
                    updateTab(tabId) {
                        it.copy(progress = newProgress)
                    }
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    super.onReceivedTitle(view, title)
                    val currentTab = _tabs.value.find { it.id == tabId }
                    if (currentTab?.url?.lowercase()?.startsWith("bgbrowser://settings") == true) {
                        return
                    }
                    updateTab(tabId) {
                        it.copy(title = if (!title.isNullOrBlank()) title else "Новая вкладка")
                    }
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    try {
                        request.grant(request.resources)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    private fun updateTab(tabId: String, transformer: (TabState) -> TabState) {
        _tabs.update { currentList ->
            currentList.map { tab ->
                if (tab.id == tabId) transformer(tab) else tab
            }
        }
    }

    fun addNewTab(initialUrl: String = "") {
        val targetUrl = if (initialUrl.isEmpty() && _homePage.value.isNotEmpty()) _homePage.value else initialUrl
        val isSettings = targetUrl.lowercase().startsWith("bgbrowser://settings")
        val newTab = TabState(
            id = UUID.randomUUID().toString(),
            url = targetUrl,
            title = if (targetUrl.isEmpty()) "Новая вкладка" else if (isSettings) "Настройки" else "Загрузка..."
        )
        
        _tabs.update { it + newTab }
        _activeTabId.value = newTab.id
        
        if (targetUrl.isNotEmpty()) {
            val wv = getOrCreateWebView(newTab.id)
            if (isSettings) {
                wv.loadUrl("about:blank")
            } else {
                wv.loadUrl(resolveUrl(targetUrl))
            }
        }
    }

    fun closeTab(tabId: String) {
        val currentList = _tabs.value
        if (currentList.size <= 1) {
            // If it's the last tab, close it but open a new empty tab so we never have 0 tabs
            destroyWebView(tabId)
            val updatedList = currentList.filter { it.id != tabId }
            _tabs.value = updatedList
            addNewTab()
            return
        }

        val indexToClose = currentList.indexOfFirst { it.id == tabId }
        destroyWebView(tabId)
        
        val updatedList = currentList.filter { it.id != tabId }
        _tabs.value = updatedList

        // If the closed tab was active, switch to another tab
        if (_activeTabId.value == tabId) {
            val newActiveIndex = if (indexToClose >= updatedList.size) updatedList.size - 1 else indexToClose
            _activeTabId.value = updatedList[newActiveIndex].id
        }
    }

    fun selectTab(tabId: String) {
        if (webViewMap.containsKey(tabId) || _tabs.value.any { it.id == tabId }) {
            _activeTabId.value = tabId
        }
    }

    fun loadUrlInActiveTab(input: String) {
        val activeId = _activeTabId.value ?: return
        var url = resolveUrl(input)
        val isSettings = url.lowercase().startsWith("bgbrowser://settings")
        
        if (!isSettings && _isTranslationModeActive.value && isTranslatableUrl(url)) {
            try {
                val targetLang = _translationTargetLanguage.value
                val encodedUrl = URLEncoder.encode(url, "UTF-8")
                url = "https://translate.google.com/translate?sl=auto&tl=$targetLang&u=$encodedUrl"
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        updateTab(activeId) {
            it.copy(
                url = url, 
                title = if (isSettings) "Настройки" else "Загрузка...",
                isTranslationBarClosed = false
            )
        }
        
        val webView = getOrCreateWebView(activeId)
        if (isSettings) {
            webView.loadUrl("about:blank")
        } else {
            webView.loadUrl(url)
        }
    }

    fun goBackInActiveTab(): Boolean {
        val activeId = _activeTabId.value ?: return false
        val webView = webViewMap[activeId] ?: return false
        if (webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return false
    }

    fun goForwardInActiveTab(): Boolean {
        val activeId = _activeTabId.value ?: return false
        val webView = webViewMap[activeId] ?: return false
        if (webView.canGoForward()) {
            webView.goForward()
            return true
        }
        return false
    }

    fun reloadActiveTab() {
        val activeId = _activeTabId.value ?: return
        val webView = webViewMap[activeId] ?: return
        webView.reload()
    }

    fun stopActiveTab() {
        val activeId = _activeTabId.value ?: return
        val webView = webViewMap[activeId] ?: return
        webView.stopLoading()
    }

    private suspend fun clearCookiesSuspend(): Boolean = suspendCancellableCoroutine { continuation ->
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies { success ->
                cookieManager.flush()
                if (continuation.isActive) {
                    continuation.resume(success)
                }
            }
        } catch (t: Throwable) {
            t.printStackTrace()
            if (continuation.isActive) {
                continuation.resume(false)
            }
        }
    }

    private suspend fun removeSessionCookiesSuspend(): Boolean = suspendCancellableCoroutine { continuation ->
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeSessionCookies { success ->
                cookieManager.flush()
                if (continuation.isActive) {
                    continuation.resume(success)
                }
            }
        } catch (t: Throwable) {
            t.printStackTrace()
            if (continuation.isActive) {
                continuation.resume(false)
            }
        }
    }

    private fun restartApplication() {
        val context = getApplication<Application>().applicationContext
        try {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            if (intent != null) {
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                context.startActivity(intent)
            }
            android.os.Process.killProcess(android.os.Process.myPid())
            java.lang.System.exit(0)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Complete panic button: immediately clears all history, cookies, cache, destroys all tabs
     */
    fun clearAllSessions(restartApp: Boolean = false) {
        // Mark clean exit in preferences
        sharedPrefs.edit().putBoolean("clean_exit", true).apply()

        // 1. Immediately wipe the local tabs list and active tab from state.
        // This unmounts all WebView elements from the Compose UI tree so they don't capture any more input/connection.
        _tabs.value = emptyList()
        _activeTabId.value = null

        // 2. Destroy and detach all existing WebViews completely
        webViewMap.forEach { (tabId, webView) ->
            try {
                // Must detach from parent first to prevent native/layout crash when destroying an attached WebView
                (webView.parent as? android.view.ViewGroup)?.removeView(webView)
                webView.stopLoading()
                webView.clearHistory()
                webView.clearCache(true)
                webView.loadUrl("about:blank")
                webView.destroy()
            } catch (t: Throwable) {
                t.printStackTrace()
            }
        }
        webViewMap.clear()

        // 3. Wiping all system browser components asynchronously inside viewModelScope
        viewModelScope.launch {
            val context = getApplication<Application>().applicationContext
            
            try {
                // Delete cookies with asynchronous callbacks and suspend until finished
                clearCookiesSuspend()
                removeSessionCookiesSuspend()
                CookieManager.getInstance().flush()
            } catch (t: Throwable) {
                t.printStackTrace()
            }

            try {
                // Delete web storage
                WebStorage.getInstance().deleteAllData()
            } catch (t: Throwable) {
                t.printStackTrace()
            }

            try {
                // Clear form data, username passwords, and http auth requests
                val webDb = android.webkit.WebViewDatabase.getInstance(context)
                webDb.clearFormData()
                webDb.clearHttpAuthUsernamePassword()
                webDb.clearUsernamePassword()
            } catch (t: Throwable) {
                t.printStackTrace()
            }

            try {
                // Clear cache on a fresh temp WebView instance to force clearing the engine's cache
                val tempWebView = WebView(context)
                tempWebView.clearCache(true)
                tempWebView.destroy()
            } catch (t: Throwable) {
                t.printStackTrace()
            }

            // Clear filesystem cache/webview directories completely!
            clearFileSystemData(context)

            // 4. Introduce a short delay (150ms) to ensure the native Chromium process finishes removing cookies on disk/memory
            delay(150)

            if (restartApp) {
                // Completely restart the application to purge in-memory network sockets/Basic Auth caches
                restartApplication()
            } else {
                // 5. Open a brand new empty tab that is 100% clean
                addNewTab()
            }
        }
    }

    private fun clearFileSystemData(context: android.content.Context) {
        try {
            // Delete cache directory
            context.cacheDir?.deleteRecursively()
            
            // Delete code_cache
            context.codeCacheDir?.deleteRecursively()
            
            // Delete app_webview directory (recursively)
            val dataDir = context.cacheDir?.parentFile
            if (dataDir != null && dataDir.exists()) {
                val webviewDir = java.io.File(dataDir, "app_webview")
                if (webviewDir.exists()) {
                    webviewDir.deleteRecursively()
                }
                
                // Also clear standard databases directory
                val databasesDir = java.io.File(dataDir, "databases")
                if (databasesDir.exists()) {
                    databasesDir.deleteRecursively()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun clearAllSessionDataOnly() {
        val context = getApplication<Application>().applicationContext
        try {
            // Delete cookies
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies { success ->
                cookieManager.flush()
            }
            cookieManager.removeSessionCookies { success ->
                cookieManager.flush()
            }
            cookieManager.flush()
        } catch (t: Throwable) {
            t.printStackTrace()
        }

        try {
            // Delete web storage
            WebStorage.getInstance().deleteAllData()
        } catch (t: Throwable) {
            t.printStackTrace()
        }

        try {
            val webDb = android.webkit.WebViewDatabase.getInstance(context)
            webDb.clearFormData()
            webDb.clearHttpAuthUsernamePassword()
            webDb.clearUsernamePassword()
        } catch (t: Throwable) {
            t.printStackTrace()
        }

        clearFileSystemData(context)
    }

    private fun destroyWebView(tabId: String) {
        val webView = webViewMap.remove(tabId) ?: return
        try {
            // Must detach from parent first to prevent native/layout crash when destroying an attached WebView
            (webView.parent as? android.view.ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.clearHistory()
            webView.clearCache(true)
            webView.loadUrl("about:blank")
            webView.destroy()
        } catch (t: Throwable) {
            t.printStackTrace()
        }
    }

    private fun resolveUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""

        val lower = trimmed.lowercase()
        if (lower.startsWith("bgbrowser://")) {
            return trimmed
        }

        if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("about:")) {
            return trimmed
        }

        // Check if input looks like a domain name (contains . and no spaces)
        val hasDot = trimmed.contains(".")
        val hasSpace = trimmed.contains(" ")
        if (hasDot && !hasSpace) {
            return "https://$trimmed"
        }

        return try {
            "https://www.google.com/search?q=${URLEncoder.encode(trimmed, "UTF-8")}"
        } catch (e: Exception) {
            "https://www.google.com/search?q=$trimmed"
        }
    }

    fun setHomePage(url: String) {
        val trimmed = url.trim()
        sharedPrefs.edit().putString("home_page", trimmed).apply()
        _homePage.value = trimmed
    }

    fun setUpdateUrl(url: String) {
        val trimmed = url.trim()
        sharedPrefs.edit().putString("update_url", trimmed).apply()
        _updateUrl.value = trimmed
    }

    fun triggerUpdateDownload(context: Context) {
        val url = _updateUrl.value.trim()
        if (url.isEmpty()) {
            Toast.makeText(context, "Пожалуйста, укажите адрес для обновления в настройках (bgbrowser://settings)", Toast.LENGTH_LONG).show()
            return
        }
        if (_updateProgress.value != null) {
            Toast.makeText(context, "Обновление уже скачивается...", Toast.LENGTH_SHORT).show()
            return
        }

        val appContext = context.applicationContext
        viewModelScope.launch(Dispatchers.IO) {
            _updateProgress.value = 0
            try {
                val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.connect()

                if (connection.responseCode != java.net.HttpURLConnection.HTTP_OK) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(appContext, "Ошибка: сервер вернул код ${connection.responseCode}", Toast.LENGTH_LONG).show()
                        _updateProgress.value = null
                    }
                    return@launch
                }

                val fileLength = connection.contentLength
                val inputStream = connection.inputStream
                
                val updateDir = appContext.externalCacheDir ?: appContext.cacheDir
                val apkFile = java.io.File(updateDir, "update.apk")
                if (apkFile.exists()) {
                    apkFile.delete()
                }

                val outputStream = java.io.FileOutputStream(apkFile)
                val data = ByteArray(4096)
                var total: Long = 0
                var count: Int
                var lastProgressUpdate = 0

                while (inputStream.read(data).also { count = it } != -1) {
                    total += count
                    if (fileLength > 0) {
                        val progress = ((total * 100) / fileLength).toInt()
                        if (progress != lastProgressUpdate) {
                            lastProgressUpdate = progress
                            _updateProgress.value = progress
                        }
                    }
                    outputStream.write(data, 0, count)
                }

                outputStream.flush()
                outputStream.close()
                inputStream.close()

                _updateProgress.value = 100

                withContext(Dispatchers.Main) {
                    installApk(appContext, apkFile)
                    _updateProgress.value = null
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, "Ошибка при загрузке: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    _updateProgress.value = null
                }
            }
        }
    }

    private fun installApk(context: Context, apkFile: java.io.File) {
        try {
            if (!apkFile.exists()) {
                Toast.makeText(context, "Файл обновления не найден", Toast.LENGTH_SHORT).show()
                return
            }

            val authority = "${context.packageName}.fileprovider"
            val apkUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                authority,
                apkFile
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(context, "Включите разрешение на установку из неизвестных источников", Toast.LENGTH_LONG).show()
                    val settingsIntent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(settingsIntent)
                }
            }

            context.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Ошибка при запуске установки: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    fun navigateHome() {
        val activeId = _activeTabId.value ?: return
        val homeUrl = _homePage.value
        if (homeUrl.isNotBlank()) {
            loadUrlInActiveTab(homeUrl)
        } else {
            // Reset to empty/start page
            updateTab(activeId) {
                it.copy(url = "", title = "Новая вкладка")
            }
            val webView = webViewMap[activeId]
            webView?.loadUrl("about:blank")
        }
    }

    fun adjustZoom(delta: Int) {
        val activeId = _activeTabId.value ?: return
        val currentTab = _tabs.value.find { it.id == activeId } ?: return
        val newZoom = (currentTab.zoomPercent + delta).coerceIn(50, 300)
        setZoomInActiveTab(newZoom)
    }

    fun resetZoom() {
        setZoomInActiveTab(100)
    }

    private fun setZoomInActiveTab(percent: Int) {
        val activeId = _activeTabId.value ?: return
        updateTab(activeId) {
            it.copy(zoomPercent = percent)
        }
        val webView = webViewMap[activeId]
        webView?.settings?.textZoom = percent
    }

    fun injectTranslationIfActive(webView: WebView?) {
        if (webView == null || !_isTranslationModeActive.value) return
        val js = """
            (function() {
                var targetLang = 'hi';
                document.cookie = "googtrans=/auto/" + targetLang + "; path=/";
                document.cookie = "googtrans=/auto/" + targetLang + "; domain=." + window.location.hostname + "; path=/";
                
                var styleId = 'google_translate_custom_style';
                if (!document.getElementById(styleId)) {
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.type = 'text/css';
                    style.innerHTML = '.goog-te-banner-frame { display: none !important; } .skiptranslate { display: none !important; } body { top: 0px !important; } .goog-tooltip { display: none !important; } .goog-tooltip:hover { display: none !important; } .goog-text-highlight { background-color: transparent !important; box-shadow: none !important; }';
                    document.head.appendChild(style);
                }
                
                var elemId = 'google_translate_element';
                if (!document.getElementById(elemId)) {
                    var div = document.createElement('div');
                    div.id = elemId;
                    div.style.display = 'none';
                    document.body.appendChild(div);
                }
                
                window.googleTranslateElementInit = function() {
                    new google.translate.TranslateElement({
                        pageLanguage: 'auto',
                        includedLanguages: targetLang,
                        layout: google.translate.TranslateElement.InlineLayout.SIMPLE,
                        autoDisplay: true
                    }, elemId);
                };
                
                if (!window.google || !window.google.translate) {
                    var script = document.createElement('script');
                    script.type = 'text/javascript';
                    script.src = 'https://translate.google.com/translate_a/element.js?cb=googleTranslateElementInit';
                    document.head.appendChild(script);
                } else {
                    window.googleTranslateElementInit();
                }
            })();
        """.trimIndent()
        webView.post {
            webView.evaluateJavascript(js, null)
        }
    }

    fun translateActiveTab(targetLang: String? = null) {
        val lang = targetLang ?: _translationTargetLanguage.value
        _translationTargetLanguage.value = lang
        _isTranslationModeActive.value = true

        val activeId = _activeTabId.value ?: return
        val currentTab = _tabs.value.find { it.id == activeId } ?: return
        val currentUrl = currentTab.url

        if (currentUrl.isBlank() || currentUrl.startsWith("bgbrowser://") || currentUrl.startsWith("about:")) {
            return
        }

        updateTab(activeId) {
            it.copy(isTranslationBarClosed = false)
        }

        val webView = webViewMap[activeId]
        if (webView != null) {
            injectTranslationIfActive(webView)
        }
    }

    fun revertActiveTabToOriginal() {
        _isTranslationModeActive.value = false
        val activeId = _activeTabId.value ?: return
        val currentTab = _tabs.value.find { it.id == activeId } ?: return

        updateTab(activeId) {
            it.copy(isTranslationBarClosed = true)
        }

        val webView = webViewMap[activeId]
        if (webView != null) {
            val clearCookieAndReloadJs = """
                (function() {
                    document.cookie = "googtrans=; expires=Thu, 01 Jan 1970 00:00:00 UTC; path=/;";
                    document.cookie = "googtrans=; expires=Thu, 01 Jan 1970 00:00:00 UTC; domain=." + window.location.hostname + "; path=/;";
                    location.reload();
                })();
            """.trimIndent()
            webView.post {
                webView.evaluateJavascript(clearCookieAndReloadJs, null)
            }
        }
    }

    fun isTranslatableUrl(url: String): Boolean {
        if (url.isBlank()) return false
        val lower = url.lowercase()
        if (lower.startsWith("bgbrowser://") || lower.startsWith("about:") || lower.startsWith("javascript:")) {
            return false
        }
        if (lower.contains("translate.google")) {
            return false
        }
        return true
    }

    fun setTranslationBarClosed(tabId: String, closed: Boolean) {
        updateTab(tabId) {
            it.copy(isTranslationBarClosed = closed)
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Wipes all traces when ViewModel is destroyed
        clearAllSessions()
    }
}
