package com.example.ui

import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BrowserViewModel
import com.example.TabState
import com.example.ui.theme.*

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.SolidColor

val TranslateIcon = ImageVector.Builder(
    name = "Translate",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(12.87f, 15.07f)
        lineTo(10.33f, 12.56f)
        lineTo(10.36f, 12.53f)
        curveTo(12.17f, 10.51f, 13.47f, 8.16f, 14.22f, 5.67f)
        horizontalLineTo(17.0f)
        verticalLineTo(3.67f)
        horizontalLineTo(10.0f)
        verticalLineTo(1.67f)
        horizontalLineTo(8.0f)
        verticalLineTo(3.67f)
        horizontalLineTo(1.0f)
        verticalLineTo(5.67f)
        horizontalLineTo(12.22f)
        curveTo(11.53f, 7.75f, 10.45f, 9.7f, 9.0f, 11.41f)
        curveTo(8.1f, 10.41f, 7.34f, 9.32f, 6.72f, 8.17f)
        horizontalLineTo(4.72f)
        curveTo(5.47f, 9.78f, 6.5f, 11.27f, 7.76f, 12.56f)
        lineTo(2.84f, 17.44f)
        lineTo(4.25f, 18.85f)
        lineTo(9.17f, 13.93f)
        lineTo(11.83f, 16.59f)
        lineTo(12.87f, 15.07f)
        close()
        moveTo(18.5f, 9.67f)
        horizontalLineTo(16.5f)
        lineTo(12.0f, 21.67f)
        horizontalLineTo(14.0f)
        lineTo(15.12f, 18.67f)
        horizontalLineTo(19.87f)
        lineTo(21.0f, 21.67f)
        horizontalLineTo(23.0f)
        lineTo(18.5f, 9.67f)
        close()
        moveTo(15.87f, 16.67f)
        lineTo(17.5f, 12.33f)
        lineTo(19.13f, 16.67f)
        horizontalLineTo(15.87f)
        close()
    }
}.build()

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
    onExitRequested: () -> Unit = {}
) {
    val tabs by viewModel.tabs.collectAsState()
    val activeTabId by viewModel.activeTabId.collectAsState()
    val activeTab = tabs.find { it.id == activeTabId }
    val httpAuthRequest by viewModel.httpAuthRequest.collectAsState()

    LaunchedEffect(activeTab?.url) {
        if (activeTab?.url?.lowercase()?.startsWith("bgbrowser://settings") != true) {
            viewModel.lockSettings()
        }
    }

    var searchInput by remember { mutableStateOf(TextFieldValue("")) }
    var isSearchInputFocused by remember { mutableStateOf(false) }
    var hasSelectedAllOnFocus by remember { mutableStateOf(false) }
    var dragAccumulator by remember { mutableStateOf(0f) }
    var dragStartIndex by remember { mutableStateOf(0) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val cameraGranted = permissions[android.Manifest.permission.CAMERA] ?: false
        val recordAudioGranted = permissions[android.Manifest.permission.RECORD_AUDIO] ?: false
        if (!cameraGranted || !recordAudioGranted) {
            android.widget.Toast.makeText(
                context,
                "Для работы некоторых сайтов требуются разрешения на камеру и микрофон.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.CAMERA,
                android.Manifest.permission.RECORD_AUDIO
            )
        )
    }

    // Keep search input in sync with current active tab URL (only when NOT focused)
    LaunchedEffect(activeTab?.url, isSearchInputFocused) {
        if (!isSearchInputFocused) {
            val currentUrl = activeTab?.url ?: ""
            val newText = if (currentUrl.startsWith("http") || currentUrl.lowercase().startsWith("bgbrowser://")) currentUrl else ""
            if (searchInput.text != newText) {
                searchInput = TextFieldValue(
                    text = newText,
                    selection = TextRange(newText.length)
                )
            }
        }
    }

    // Intercept back presses to go back in the active tab history or close tab switcher
    val canGoBack = activeTab?.canGoBack == true
    BackHandler(enabled = showTabSwitcher || canGoBack) {
        if (showTabSwitcher) {
            showTabSwitcher = false
        } else if (canGoBack) {
            viewModel.goBackInActiveTab()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.statusBarsPadding()
            ) {
                Column {
                    // Toolbar row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Home Button (Кнопка домой)
                        IconButton(
                            onClick = { viewModel.navigateHome() },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("home_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "Домой",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // 2. Search & Address Omnibox (Адресная строка)
                        BasicTextField(
                            value = searchInput,
                            onValueChange = { newValue ->
                                if (isSearchInputFocused && !hasSelectedAllOnFocus) {
                                    hasSelectedAllOnFocus = true
                                    searchInput = newValue.copy(
                                        selection = TextRange(newValue.text.length, 0)
                                    )
                                } else {
                                    searchInput = newValue
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(19.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(19.dp)
                                )
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused && !isSearchInputFocused) {
                                        hasSelectedAllOnFocus = false
                                    }
                                    isSearchInputFocused = focusState.isFocused
                                }
                                .pointerInput(isSearchInputFocused, searchInput.text) {
                                    if (isSearchInputFocused) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { _ ->
                                                dragStartIndex = searchInput.selection.start
                                                dragAccumulator = 0f
                                            },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragAccumulator += dragAmount
                                                val charWidthPx = 8.dp.toPx()
                                                val charOffset = (dragAccumulator / charWidthPx).toInt()
                                                val newIndex = (dragStartIndex + charOffset).coerceIn(0, searchInput.text.length)
                                                if (newIndex != searchInput.selection.start) {
                                                    searchInput = searchInput.copy(selection = TextRange(newIndex))
                                                }
                                            }
                                        )
                                    }
                                }
                                .testTag("address_bar"),
                            textStyle = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (searchInput.text.isNotBlank()) {
                                        viewModel.loadUrlInActiveTab(searchInput.text)
                                        keyboardController?.hide()
                                    }
                                }
                            ),
                            decorationBox = { innerTextField ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Text Area (horizontally scrollable, centers text perfectly)
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (searchInput.text.isEmpty()) {
                                            Text(
                                                text = "Поиск или URL",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            }
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        // 3. Zoom Button (Кнопка увеличения/уменьшения)
                        var showZoomMenu by remember { mutableStateOf(false) }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable { showZoomMenu = true }
                                .testTag("zoom_button")
                        ) {
                            val activeZoom = activeTab?.zoomPercent ?: 100
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Text(
                                    text = "Aa",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 11.sp
                                )
                                Text(
                                    text = "${activeZoom}%",
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 7.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    lineHeight = 7.sp
                                )
                            }

                            DropdownMenu(
                                expanded = showZoomMenu,
                                onDismissRequest = { showZoomMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("A+ (+10%)") },
                                    onClick = {
                                        viewModel.adjustZoom(10)
                                        showZoomMenu = false
                                    },
                                    leadingIcon = { Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ChromeBlue) }
                                )
                                DropdownMenuItem(
                                    text = { Text("A- (-10%)") },
                                    onClick = {
                                        viewModel.adjustZoom(-10)
                                        showZoomMenu = false
                                    },
                                    leadingIcon = { Text("—", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ChromeRed) }
                                )
                                DropdownMenuItem(
                                    text = { Text("100% сбросить") },
                                    onClick = {
                                        viewModel.resetZoom()
                                        showZoomMenu = false
                                    },
                                    leadingIcon = { Text("=", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // 4. Trash Button (Кнопка корзины для очистки сессий - черная)
                        IconButton(
                            onClick = { showClearConfirmDialog = true },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("panic_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Очистить сессию",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // 5. Three-dots Menu (Три точки для параметров/настроек)
                        var showMenu by remember { mutableStateOf(false) }
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("three_dots_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Параметры",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                // Moved Tab Switcher Option here
                                DropdownMenuItem(
                                    text = { Text("Вкладки (${tabs.size})") },
                                    onClick = {
                                        showTabSwitcher = true
                                        showMenu = false
                                    },
                                    modifier = Modifier.testTag("tab_switcher_button"),
                                    leadingIcon = {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .border(
                                                    width = 1.5.dp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                        ) {
                                            Text(
                                                text = tabs.size.toString(),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                lineHeight = 9.sp
                                            )
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Вперед") },
                                    onClick = {
                                        viewModel.goForwardInActiveTab()
                                        showMenu = false
                                    },
                                    enabled = activeTab?.canGoForward == true,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Вперед"
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (activeTab?.isLoading == true) "Остановить" else "Обновить") },
                                    onClick = {
                                        if (activeTab?.isLoading == true) {
                                            viewModel.stopActiveTab()
                                        } else {
                                            viewModel.reloadActiveTab()
                                        }
                                        showMenu = false
                                    },
                                    enabled = activeTab != null,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (activeTab?.isLoading == true) Icons.Default.Close else Icons.Default.Refresh,
                                            contentDescription = "Обновить"
                                        )
                                    }
                                )
                                 DropdownMenuItem(
                                    text = { Text("Перевести на хинди") },
                                    onClick = {
                                        viewModel.translateActiveTab()
                                        showMenu = false
                                    },
                                    enabled = activeTab != null && activeTab.url.isNotEmpty() && !activeTab.url.startsWith("bgbrowser://") && !activeTab.url.startsWith("about:"),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = TranslateIcon,
                                            contentDescription = "Перевести на хинди"
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Параметры") },
                                    onClick = {
                                        if (activeTab != null) {
                                            viewModel.loadUrlInActiveTab("bgbrowser://settings")
                                        } else {
                                            viewModel.addNewTab("bgbrowser://settings")
                                        }
                                        showMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "Параметры"
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Обновить приложение") },
                                    onClick = {
                                        viewModel.triggerUpdateDownload(context)
                                        showMenu = false
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Обновить приложение"
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Loading progress indicator
                    if (activeTab?.isLoading == true && activeTab.progress < 100) {
                        LinearProgressIndicator(
                            progress = { activeTab.progress / 100f },
                            color = ChromeBlue,
                            trackColor = ChromeBlue.copy(alpha = 0.15f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (activeTab != null) {
                val currentUrl = activeTab.url
                val isTranslationModeActive by viewModel.isTranslationModeActive.collectAsState()
                val isTranslated = isTranslationModeActive

                Column(modifier = Modifier.fillMaxSize()) {
                    if (isTranslated && !activeTab.isTranslationBarClosed) {
                        val defaultTargetLang by viewModel.translationTargetLanguage.collectAsState()
                        TranslationBar(
                            isTranslated = isTranslated,
                            isClosed = false,
                            defaultTargetLang = defaultTargetLang,
                            onCloseClick = {
                                viewModel.setTranslationBarClosed(activeTab.id, true)
                            },
                            onTranslateClick = { lang ->
                                viewModel.translateActiveTab(lang)
                            },
                            onShowOriginalClick = {
                                viewModel.revertActiveTabToOriginal()
                            }
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        if (currentUrl.isEmpty() || currentUrl == "about:blank") {
                            NewTabPage(
                                onSearch = { query ->
                                    viewModel.loadUrlInActiveTab(query)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (currentUrl.lowercase().startsWith("bgbrowser://settings")) {
                            val isSettingsUnlocked by viewModel.isSettingsUnlocked.collectAsState()
                            if (isSettingsUnlocked) {
                                TabSettingsPage(
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                SettingsUnlockPage(
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            // Render the real active WebView
                            key(activeTab.id) {
                                val webView = viewModel.getOrCreateWebView(activeTab.id)
                                WebViewContainer(
                                    webView = webView,
                                    isLoading = activeTab.isLoading,
                                    modifier = Modifier.fillMaxSize().testTag("webview_container")
                                )
                            }
                        }
                    }
                }
            } else {
                // Empty state if no tabs open
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Нет открытых вкладок",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { viewModel.addNewTab() }) {
                            Text("Открыть вкладку")
                        }
                    }
                }
            }
        }
    }

    // Confirmation dialog before completely wiping the session
    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = ChromeRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Очистить сессию?")
                }
            },
            text = {
                Text(text = "Вы уверены, что хотите полностью закрыть все вкладки, очистить куки, историю и кэш? Это действие необратимо.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ChromeRed),
                    onClick = {
                        showClearConfirmDialog = false
                        viewModel.clearAllSessions(restartApp = true)
                        // Give a subtle hint
                        android.widget.Toast.makeText(context, "Сессия и история полностью удалены!", android.widget.Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Да, очистить", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Отмена")
                }
            },
            modifier = Modifier.testTag("clear_session_dialog")
        )
    }

    if (httpAuthRequest != null) {
        val request = httpAuthRequest!!
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        val usernameFocusRequester = remember { FocusRequester() }
        val passwordFocusRequester = remember { FocusRequester() }

        LaunchedEffect(Unit) {
            try {
                usernameFocusRequester.requestFocus()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        AlertDialog(
            onDismissRequest = {
                request.handler.cancel()
                viewModel.clearHttpAuth()
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = ChromeBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Вход на сайт")
                }
            },
            text = {
                Column {
                    Text(
                        text = "Сервер ${request.host} запрашивает имя пользователя и пароль. Данные будут переданы в открытом виде.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (request.realm.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Область (Realm): ${request.realm}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Имя пользователя") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { passwordFocusRequester.requestFocus() },
                            onDone = { passwordFocusRequester.requestFocus() },
                            onGo = { passwordFocusRequester.requestFocus() },
                            onSearch = { passwordFocusRequester.requestFocus() },
                            onSend = { passwordFocusRequester.requestFocus() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(usernameFocusRequester)
                            .onKeyEvent { keyEvent ->
                                val isEnter = keyEvent.key == Key.Enter || 
                                              keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_ENTER
                                if (isEnter) {
                                    if (keyEvent.type == KeyEventType.KeyDown) {
                                        passwordFocusRequester.requestFocus()
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Пароль") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Done,
                            keyboardType = KeyboardType.Password
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                request.handler.proceed(username, password)
                                viewModel.clearHttpAuth()
                            },
                            onDone = {
                                request.handler.proceed(username, password)
                                viewModel.clearHttpAuth()
                            },
                            onGo = {
                                request.handler.proceed(username, password)
                                viewModel.clearHttpAuth()
                            },
                            onSearch = {
                                request.handler.proceed(username, password)
                                viewModel.clearHttpAuth()
                            },
                            onSend = {
                                request.handler.proceed(username, password)
                                viewModel.clearHttpAuth()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(passwordFocusRequester)
                            .onKeyEvent { keyEvent ->
                                val isEnter = keyEvent.key == Key.Enter || 
                                              keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_ENTER
                                if (isEnter) {
                                    if (keyEvent.type == KeyEventType.KeyDown) {
                                        request.handler.proceed(username, password)
                                        viewModel.clearHttpAuth()
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ChromeBlue),
                    onClick = {
                        request.handler.proceed(username, password)
                        viewModel.clearHttpAuth()
                    }
                ) {
                    Text("Войти", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        request.handler.cancel()
                        viewModel.clearHttpAuth()
                    }
                ) {
                    Text("Отмена")
                }
            },
            modifier = Modifier.testTag("http_auth_dialog")
        )
    }

    // Fullscreen dialog for Tab Switching (Grid layout just like Google Chrome on mobile!)
    if (showTabSwitcher) {
        TabSwitcherOverlay(
            tabs = tabs,
            activeTabId = activeTabId,
            onDismiss = { showTabSwitcher = false },
            onTabSelected = { tabId ->
                viewModel.selectTab(tabId)
                showTabSwitcher = false
            },
            onTabClosed = { tabId ->
                viewModel.closeTab(tabId)
            },
            onNewTab = {
                viewModel.addNewTab()
                showTabSwitcher = false
            },
            onClearAll = {
                viewModel.clearAllSessions(restartApp = true)
                showTabSwitcher = false
                android.widget.Toast.makeText(context, "Вся история и вкладки очищены!", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }

    // App Update download progress overlay dialog
    val updateProgress by viewModel.updateProgress.collectAsState()
    if (updateProgress != null) {
        val progressVal = updateProgress ?: 0
        Dialog(
            onDismissRequest = { /* Prevent accidental dismiss */ },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        progress = { progressVal.toFloat() / 100f },
                        color = ChromeBlue,
                        trackColor = ChromeBlue.copy(alpha = 0.15f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = if (progressVal < 100) "Загрузка обновления..." else "Запуск установки...",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Загружено: $progressVal%",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = ChromeBlue
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { progressVal.toFloat() / 100f },
                        color = ChromeBlue,
                        trackColor = ChromeBlue.copy(alpha = 0.15f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Пожалуйста, не закрывайте приложение. По окончании загрузки запустится автоматическая установка пакета.",
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

/**
 * A sleek scrollable list of tabs at the top, just like Chrome desktop/tablet tab strip
 */
@Composable
fun HorizontalTabStrip(
    tabs: List<TabState>,
    activeTabId: String?,
    onTabSelected: (String) -> Unit,
    onTabClosed: (String) -> Unit,
    onNewTabClicked: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val isActive = tab.id == activeTabId
            val tabBg = if (isActive) MaterialTheme.colorScheme.surface else Color.Transparent
            val borderModifier = if (isActive) {
                Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            } else Modifier

            Row(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(tabBg)
                    .then(borderModifier)
                    .clickable { onTabSelected(tab.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .widthIn(max = 140.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tiny Chrome-like circle color indicator (dynamic)
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isActive) ChromeBlue else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                )

                Spacer(modifier = Modifier.width(6.dp))

                // Title of the page
                Text(
                    text = tab.title,
                    fontSize = 12.sp,
                    maxLines = 1,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(4.dp))

                // Close tab button ('X')
                IconButton(
                    onClick = { onTabClosed(tab.id) },
                    modifier = Modifier.size(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Закрыть вкладку",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        // "+" button to add a new tab
        IconButton(
            onClick = onNewTabClicked,
            modifier = Modifier
                .padding(start = 4.dp)
                .size(32.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Новая вкладка",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Beautiful styled representation of Chrome logo using dynamic Canvas geometry
 */
@Composable
fun ChromeLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = size.center
        val radius = size.minDimension / 2f
        
        // Circular sectors parameters
        val innerBlueRadius = radius * 0.35f
        val whiteRingRadius = radius * 0.45f
        
        // Base Chrome colors sectors (Approximation of Chrome's angular arrangement)
        // Red (Top sector)
        drawArc(
            color = ChromeRed,
            startAngle = -150f,
            sweepAngle = 120f,
            useCenter = true
        )
        // Green (Bottom-Right sector)
        drawArc(
            color = ChromeGreen,
            startAngle = -30f,
            sweepAngle = 120f,
            useCenter = true
        )
        // Yellow (Bottom-Left sector)
        drawArc(
            color = ChromeYellow,
            startAngle = 90f,
            sweepAngle = 120f,
            useCenter = true
        )
        
        // Clean high-contrast boundary circle lines
        drawCircle(
            color = Color.White,
            radius = whiteRingRadius
        )
        
        // Inner Chrome Blue core
        drawCircle(
            color = ChromeBlue,
            radius = innerBlueRadius
        )
    }
}

/**
 * Custom-tailored Chrome-like Start Page (New Tab)
 */
@Composable
fun NewTabPage(
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var queryText by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 40.dp)
        ) {
            // WMS Logo Image (Beautiful dynamic gradient badge with NO outline)
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0D47A1), // Deep Royal Blue
                                Color(0xFF1976D2), // Medium Blue
                                Color(0xFF42A5F5)  // Light Cerulean
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "WMS",
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif,
                    letterSpacing = 2.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // BG Browser Title
            Text(
                text = "BG Browser",
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Central search omnibox Card
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    Spacer(modifier = Modifier.width(12.dp))

                    TextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        placeholder = { Text("Поиск или адрес веб-сайта", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (queryText.isNotBlank()) {
                                    onSearch(queryText)
                                    keyboardController?.hide()
                                }
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    if (queryText.isNotEmpty()) {
                        IconButton(onClick = { queryText = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Очистить")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // High privacy summary card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = ChromeGreen,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = "Максимальная приватность",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Пароли не сохраняются. История, кэш и файлы сессии будут автоматически и бесследно удалены при закрытии.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
    }
}

data class ShortcutItem(
    val name: String,
    val url: String,
    val color: Color,
    val initials: String
)

/**
 * Beautiful full screen Grid overlay showing all open Chrome tabs as grid cards
 */
@Composable
fun TabSwitcherOverlay(
    tabs: List<TabState>,
    activeTabId: String?,
    onDismiss: () -> Unit,
    onTabSelected: (String) -> Unit,
    onTabClosed: (String) -> Unit,
    onNewTab: () -> Unit,
    onClearAll: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Toolbar for Tab Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Назад к браузеру")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Открытые вкладки (${tabs.size})",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row {
                        // Clear All button
                        IconButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("tab_switcher_clear_all")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Закрыть всё",
                                tint = ChromeRed
                            )
                        }

                        // Add new tab button
                        IconButton(
                            onClick = onNewTab,
                            modifier = Modifier.testTag("tab_switcher_add_tab")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Новая вкладка",
                                tint = ChromeBlue
                            )
                        }
                    }
                }

                // Grid of open tabs
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(tabs) { tab ->
                        val isActive = tab.id == activeTabId
                        val borderStroke = if (isActive) {
                            BorderStroke(3.dp, ChromeBlue)
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        }

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            border = borderStroke,
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.8f)
                                .clickable { onTabSelected(tab.id) }
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Tab Card Title Header
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isActive) ChromeBlue.copy(alpha = 0.08f) else Color.Transparent)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // Title text
                                    Text(
                                        text = tab.title,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    // Close button
                                    IconButton(
                                        onClick = { onTabClosed(tab.id) },
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Закрыть вкладку",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                                // Visual body / miniature placeholder of the webpage
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(if (isActive) ChromeBlue else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (tab.title.isNotEmpty()) tab.title.take(1).uppercase() else "N",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = if (tab.url.startsWith("http")) tab.url.removePrefix("https://").removePrefix("http://").take(30) else "Пустая вкладка",
                                            fontSize = 9.sp,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom actions
                Button(
                    onClick = onNewTab,
                    colors = ButtonDefaults.buttonColors(containerColor = ChromeBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 48.dp)
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Открыть новую вкладку", fontSize = 16.sp, color = Color.White)
                }
            }
        }
    }
}

/**
 * High-performance WebView interop wrapper for Jetpack Compose with Swipe-to-refresh
 */
@Composable
fun WebViewContainer(
    webView: WebView,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            // Decouple WebView from previous parent to prevent memory leaks/re-parenting crash
            (webView.parent as? android.view.ViewGroup)?.removeView(webView)
            
            androidx.swiperefreshlayout.widget.SwipeRefreshLayout(context).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                addView(webView, android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                ))
                setColorSchemeColors(
                    android.graphics.Color.parseColor("#1A73E8") // ChromeBlue
                )
                setOnRefreshListener {
                    webView.reload()
                }
            }
        },
        update = { swipeRefresh ->
            swipeRefresh.isRefreshing = isLoading
        },
        modifier = modifier
    )
}

@Composable
fun TabSettingsPage(
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val homePageUrl by viewModel.homePage.collectAsState()
    var homePageInput by remember(homePageUrl) { mutableStateOf(homePageUrl) }
    var showSavedMessage by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Text(
            text = "Настройки BG Browser",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        // Homepage config section
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Домашняя страница",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Введите URL-адрес для кнопки Домой (или оставьте пустым для новой вкладки):",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = homePageInput,
                    onValueChange = { homePageInput = it },
                    placeholder = { Text("например, https://google.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (homePageUrl.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                viewModel.setHomePage("")
                                homePageInput = ""
                            }
                        ) {
                            Text("Сбросить", color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        onClick = {
                            viewModel.setHomePage(homePageInput)
                            showSavedMessage = true
                        }
                    ) {
                        Text("Сохранить", color = Color.White)
                    }
                }
                if (showSavedMessage) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "✓ Настройки успешно сохранены!",
                        color = ChromeGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    LaunchedEffect(showSavedMessage) {
                        kotlinx.coroutines.delay(3000)
                        showSavedMessage = false
                    }
                }
            }
        }

        // Theme selection section
        val currentThemeMode by viewModel.themeMode.collectAsState()

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Тема оформления",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Выберите цветовую схему приложения (светлая, темная или системная):",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val themeOptions = listOf(
                        "system" to "Системная",
                        "light" to "Светлая",
                        "dark" to "Темная"
                    )

                    themeOptions.forEach { (mode, label) ->
                        val isSelected = currentThemeMode == mode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    viewModel.setThemeMode(mode)
                                }
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Password modification section
        val settingsPassword by viewModel.settingsPassword.collectAsState()
        var passwordInput by remember(settingsPassword) { mutableStateOf(settingsPassword) }
        var showPasswordSavedMessage by remember { mutableStateOf(false) }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Пароль доступа к параметрам",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Пароль, который запрашивается при переходе в настройки bgbrowser://settings:",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    placeholder = { Text("Введите новый пароль") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        onClick = {
                            viewModel.setSettingsPassword(passwordInput)
                            showPasswordSavedMessage = true
                        }
                    ) {
                        Text("Сохранить пароль", color = Color.White)
                    }
                }
                if (showPasswordSavedMessage) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "✓ Пароль успешно изменен!",
                        color = ChromeGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    LaunchedEffect(showPasswordSavedMessage) {
                        kotlinx.coroutines.delay(3000)
                        showPasswordSavedMessage = false
                    }
                }
            }
        }

        // Session clear section
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = ChromeRed,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Приватность и сессия",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Полностью очистить текущую сессию: закроет все вкладки и удалит историю, куки и кэш.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ChromeRed),
                    onClick = {
                        viewModel.clearAllSessions(restartApp = true)
                        android.widget.Toast.makeText(context, "Сессия и история полностью удалены!", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Удалить все данные сессии", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun SettingsUnlockPage(
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val settingsPassword by viewModel.settingsPassword.collectAsState()
    var passwordInput by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Заблокировано",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = "Доступ ограничен",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "Для изменения параметров браузера введите пароль.",
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { 
                        passwordInput = it 
                        showError = false
                    },
                    label = { Text("Пароль доступа") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done,
                        keyboardType = KeyboardType.Password
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (passwordInput.trim() == settingsPassword) {
                                viewModel.unlockSettings()
                            } else {
                                showError = true
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onKeyEvent { keyEvent ->
                            val isEnter = keyEvent.key == Key.Enter || 
                                          keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_ENTER
                            if (isEnter) {
                                if (keyEvent.type == KeyEventType.KeyDown) {
                                    if (passwordInput.trim() == settingsPassword) {
                                        viewModel.unlockSettings()
                                    } else {
                                        showError = true
                                    }
                                }
                                true
                            } else {
                                false
                            }
                        }
                )
                
                if (showError) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Неверный пароль. Попробуйте еще раз.",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Button(
                    onClick = {
                        if (passwordInput.trim() == settingsPassword) {
                            viewModel.unlockSettings()
                        } else {
                            showError = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Войти", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun TranslationBar(
    isTranslated: Boolean,
    isClosed: Boolean,
    defaultTargetLang: String,
    onCloseClick: () -> Unit,
    onTranslateClick: (String) -> Unit,
    onShowOriginalClick: () -> Unit
) {
    if (isClosed) return
    
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = TranslateIcon,
                contentDescription = "Перевод страниц",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Toggle Button 1: Original
                TextButton(
                    onClick = { onShowOriginalClick() },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = if (!isTranslated) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ),
                    modifier = Modifier
                        .height(32.dp)
                        .padding(horizontal = 2.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Оригинал",
                        fontSize = 12.sp,
                        fontWeight = if (!isTranslated) FontWeight.Bold else FontWeight.Normal
                    )
                }

                Text(
                    text = "|",
                    color = MaterialTheme.colorScheme.outlineVariant,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // Toggle Button 2: Hindi (no menu/dropdown)
                TextButton(
                    onClick = { 
                        if (!isTranslated) {
                            onTranslateClick("hi")
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = if (isTranslated) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ),
                    modifier = Modifier
                        .height(32.dp)
                        .padding(horizontal = 2.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Хинди (हिन्दी)",
                        fontSize = 12.sp,
                        fontWeight = if (isTranslated) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            IconButton(
                onClick = { onCloseClick() },
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Закрыть",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
