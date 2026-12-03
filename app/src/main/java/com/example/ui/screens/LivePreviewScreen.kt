package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.ChromeMode
import com.example.model.UserAgentMode
import com.example.model.WebProject
import com.example.ui.theme.MonoCodeStyle

data class ConsoleLogEntry(
    val level: String,
    val message: String,
    val line: Int,
)

@Composable
fun LivePreviewScreen(
    project: WebProject,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val homeUrl = remember(project.websiteUrl) { WebProject.normalizeUrl(project.websiteUrl) }
    val homeHost = remember(homeUrl) { runCatching { Uri.parse(homeUrl).host.orEmpty() }.getOrDefault("") }
    val brandAccent = remember(project.primaryColorHex) { parseColorSafe(project.primaryColorHex) }

    var currentUrl by remember(homeUrl) { mutableStateOf(homeUrl) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var phoneViewportMode by remember { mutableStateOf(true) }
    var showConsole by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val consoleLogs = remember { mutableStateListOf<ConsoleLogEntry>() }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        // Preview Controls Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = { if (canGoBack) webViewRef?.goBack() },
                        enabled = canGoBack,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "WebView back")
                    }
                    IconButton(
                        onClick = { if (canGoForward) webViewRef?.goForward() },
                        enabled = canGoForward,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "WebView forward")
                    }
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preview_reload_button"),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reload page")
                    }
                    IconButton(
                        onClick = { webViewRef?.loadUrl(homeUrl) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Default.Home, contentDescription = "Home URL")
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    FilterChip(
                        selected = phoneViewportMode,
                        onClick = { phoneViewportMode = !phoneViewportMode },
                        label = { Text(if (phoneViewportMode) "Phone" else "Expanded") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (phoneViewportMode) Icons.Default.PhoneAndroid else Icons.Default.TabletAndroid,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )

                    IconButton(
                        onClick = { showConsole = !showConsole },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preview_console_toggle"),
                    ) {
                        Icon(
                            Icons.Default.Terminal,
                            contentDescription = "Toggle console logs",
                            tint = if (showConsole) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    IconButton(
                        onClick = {
                            val offline = project.offlineHtml.ifBlank { WebProject.DEFAULT_OFFLINE_HTML }
                            webViewRef?.loadDataWithBaseURL(null, offline, "text/html", "UTF-8", null)
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Default.WifiOff, contentDescription = "Test offline page")
                    }

                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in browser")
                    }
                }

                Text(
                    text = currentUrl,
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                )
            }
        }

        // Simulated Device Frame + Real Android WebView
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(if (phoneViewportMode) 12.dp else 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            val useFramedPhone = phoneViewportMode && maxWidth > 380.dp
            val frameModifier = if (useFramedPhone) {
                Modifier
                    .widthIn(max = 412.dp)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        width = 2.dp,
                        color = brandAccent.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(26.dp),
                    )
            } else {
                Modifier.fillMaxSize()
            }

            Column(
                modifier = frameModifier.background(MaterialTheme.colorScheme.surface),
            ) {
                // Simulated ChromeMode.TOP_BAR
                if (project.chromeModeEnum == ChromeMode.TOP_BAR) {
                    Surface(
                        color = brandAccent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = project.appName.ifBlank { "Web App" },
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.35f))
                            )
                        }
                    }
                }

                if (project.showProgressBar && isLoading && progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        color = brandAccent,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("live_preview_webview"),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                applyWebSettings(this, project)

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                        isLoading = newProgress < 100
                                    }

                                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                        if (consoleMessage != null) {
                                            consoleLogs.add(
                                                0,
                                                ConsoleLogEntry(
                                                    level = consoleMessage.messageLevel().name,
                                                    message = consoleMessage.message(),
                                                    line = consoleMessage.lineNumber(),
                                                )
                                            )
                                            if (consoleLogs.size > 60) {
                                                consoleLogs.removeAt(consoleLogs.lastIndex)
                                            }
                                        }
                                        return true
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        isLoading = true
                                        if (!url.isNullOrBlank()) currentUrl = url
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        isLoading = false
                                        if (!url.isNullOrBlank()) currentUrl = url
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true

                                        if (project.customCss.isNotBlank()) {
                                            val escapedCss = project.customCss
                                                .replace("\\", "\\\\")
                                                .replace("'", "\\'")
                                                .replace("\n", " ")
                                            val cssScript = "(function(){var s=document.createElement('style');s.innerText='$escapedCss';document.head.appendChild(s);})();"
                                            view?.evaluateJavascript(cssScript, null)
                                        }
                                        if (project.customJs.isNotBlank()) {
                                            view?.evaluateJavascript(project.customJs, null)
                                        }
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val target = request?.url ?: return false
                                        if (project.openExternalInBrowser && homeHost.isNotEmpty() && target.host != homeHost) {
                                            runCatching {
                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, target))
                                            }
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            val fallback = project.offlineHtml.ifBlank { WebProject.DEFAULT_OFFLINE_HTML }
                                            view?.loadDataWithBaseURL(null, fallback, "text/html", "UTF-8", null)
                                        }
                                    }
                                }

                                loadUrl(homeUrl)
                                webViewRef = this
                            }
                        },
                        update = { webView ->
                            applyWebSettings(webView, project)
                        },
                    )
                }

                // Simulated ChromeMode.BOTTOM_NAV
                if (project.chromeModeEnum == ChromeMode.BOTTOM_NAV) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { if (canGoBack) webViewRef?.goBack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                            IconButton(onClick = { webViewRef?.loadUrl(homeUrl) }) {
                                Icon(Icons.Default.Home, contentDescription = "Home")
                            }
                            IconButton(onClick = { webViewRef?.reload() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reload")
                            }
                            IconButton(onClick = { if (canGoForward) webViewRef?.goForward() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                            }
                        }
                    }
                }
            }
        }

        // Expandable Console Drawer
        AnimatedVisibility(visible = showConsole) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "WebView Console (${consoleLogs.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(onClick = { consoleLogs.clear() }) {
                            Text("Clear")
                        }
                    }
                    if (consoleLogs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No console messages captured yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(consoleLogs) { log ->
                                Text(
                                    text = "[${log.level}:L${log.line}] ${log.message}",
                                    style = MonoCodeStyle,
                                    color = if (log.level == "ERROR") {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun applyWebSettings(webView: WebView, project: WebProject) {
    webView.settings.apply {
        javaScriptEnabled = project.jsEnabled
        domStorageEnabled = project.domStorageEnabled
        builtInZoomControls = project.zoomControlsEnabled
        displayZoomControls = false
        userAgentString = when (project.userAgentModeEnum) {
            UserAgentMode.DESKTOP ->
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            UserAgentMode.CUSTOM ->
                project.customUserAgent.ifBlank { null }
            UserAgentMode.MOBILE -> null
        }
    }
}
