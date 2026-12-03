package com.example.generator

import com.example.model.ChromeMode
import com.example.model.OrientationMode
import com.example.model.UserAgentMode
import com.example.model.WebProject

data class GeneratedSourceFile(
    val relativePath: String,
    val language: String,
    val content: String,
)

object ProjectCodeGenerator {

    fun generateProjectFiles(project: WebProject): List<GeneratedSourceFile> {
        val pkg = project.packageName.trim().lowercase()
            .ifEmpty { "com.web2apk.myapp" }
        val pkgPath = pkg.replace('.', '/')
        val appNameSafe = escapeXml(project.appName.trim().ifEmpty { "My Web App" })
        val slug = appSlug(project)

        return listOf(
            GeneratedSourceFile(
                relativePath = "app/src/main/java/$pkgPath/MainActivity.kt",
                language = "Kotlin",
                content = generateMainActivity(project, pkg),
            ),
            GeneratedSourceFile(
                relativePath = "app/src/main/AndroidManifest.xml",
                language = "XML",
                content = generateManifest(project),
            ),
            GeneratedSourceFile(
                relativePath = "app/build.gradle.kts",
                language = "Gradle Kotlin",
                content = generateAppBuildGradle(project, pkg),
            ),
            GeneratedSourceFile(
                relativePath = "build.gradle.kts",
                language = "Gradle Kotlin",
                content = generateRootBuildGradle(),
            ),
            GeneratedSourceFile(
                relativePath = "settings.gradle.kts",
                language = "Gradle Kotlin",
                content = generateSettingsGradle(slug),
            ),
            GeneratedSourceFile(
                relativePath = "app/src/main/res/values/strings.xml",
                language = "XML",
                content = """<resources>
    <string name="app_name">$appNameSafe</string>
</resources>
""",
            ),
            GeneratedSourceFile(
                relativePath = "app/src/main/res/values/colors.xml",
                language = "XML",
                content = """<resources>
    <color name="brand_primary">${WebProject.normalizeColorHex(project.primaryColorHex)}</color>
</resources>
""",
            ),
            GeneratedSourceFile(
                relativePath = "app/src/main/res/values/themes.xml",
                language = "XML",
                content = """<resources>
    <style name="Theme.Web2ApkWrapper" parent="android:Theme.Material.Light.NoActionBar" />
</resources>
""",
            ),
            GeneratedSourceFile(
                relativePath = "app/src/main/assets/offline.html",
                language = "HTML",
                content = project.offlineHtml.ifBlank { WebProject.DEFAULT_OFFLINE_HTML },
            ),
            GeneratedSourceFile(
                relativePath = ".github/workflows/build-apk.yml",
                language = "YAML",
                content = generateGithubWorkflow(slug),
            ),
            GeneratedSourceFile(
                relativePath = "README.md",
                language = "Markdown",
                content = generateReadme(project, pkg),
            ),
        )
    }

    fun appSlug(project: WebProject): String =
        project.appName.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "web2apk-app" }

    private fun generateSettingsGradle(slug: String): String = """pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "$slug"
include(":app")
"""

    private fun generateRootBuildGradle(): String = """plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
"""

    private fun generateAppBuildGradle(project: WebProject, pkg: String): String = """plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "$pkg"
    compileSdk = 35

    defaultConfig {
        applicationId = "$pkg"
        minSdk = 24
        targetSdk = 35
        versionCode = ${project.versionCode}
        versionName = "${escapeKotlinString(project.versionName)}"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.00"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
}
"""

    private fun generateManifest(project: WebProject): String {
        val permsXml = project.permissions
            .distinct()
            .ifEmpty { listOf("INTERNET") }
            .joinToString("\n") { perm ->
                "    <uses-permission android:name=\"android.permission.$perm\" />"
            }

        val screenOrientationAttr = when (project.orientationModeEnum) {
            OrientationMode.PORTRAIT -> "\n            android:screenOrientation=\"portrait\""
            OrientationMode.LANDSCAPE -> "\n            android:screenOrientation=\"landscape\""
            OrientationMode.AUTO -> ""
        }

        return """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

$permsXml

    <application
        android:allowBackup="true"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.Web2ApkWrapper">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:configChanges="orientation|screenSize|keyboardHidden"$screenOrientationAttr>
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
"""
    }

    private fun generateMainActivity(project: WebProject, pkg: String): String {
        val targetUrl = escapeKotlinString(WebProject.normalizeUrl(project.websiteUrl))
        val appTitle = escapeKotlinString(project.appName.ifBlank { "My Web App" })
        val customCssEscaped = escapeKotlinString(project.customCss)
        val customJsEscaped = escapeKotlinString(project.customJs)
        val uaLine = when (project.userAgentModeEnum) {
            UserAgentMode.DESKTOP ->
                "settings.userAgentString = \"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36\""
            UserAgentMode.CUSTOM ->
                "settings.userAgentString = \"${escapeKotlinString(project.customUserAgent)}\""
            UserAgentMode.MOBILE ->
                "// Default Android WebView Mobile User-Agent"
        }

        val showTopBar = project.chromeModeEnum == ChromeMode.TOP_BAR
        val showBottomNav = project.chromeModeEnum == ChromeMode.BOTTOM_NAV

        return """package $pkg

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val brandColor = Color(android.graphics.Color.parseColor("${WebProject.normalizeColorHex(project.primaryColorHex)}"))
            MaterialTheme(colorScheme = darkColorScheme(primary = brandColor)) {
                WebWrapperScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebWrapperScreen() {
    val homeUrl = "$targetUrl"
    val homeHost = remember { Uri.parse(homeUrl).host.orEmpty() }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    Scaffold(
        topBar = {
            if ($showTopBar) {
                TopAppBar(
                    title = { Text("$appTitle", maxLines = 1) },
                    actions = {
                        IconButton(onClick = { webViewRef?.reload() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if ($showBottomNav) {
                NavigationBar {
                    NavigationBarItem(
                        selected = false,
                        onClick = { if (canGoBack) webViewRef?.goBack() },
                        icon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") },
                        label = { Text("Back") }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = { webViewRef?.loadUrl(homeUrl) },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = { webViewRef?.reload() },
                        icon = { Icon(Icons.Default.Refresh, contentDescription = "Reload") },
                        label = { Text("Reload") }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() },
                        icon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward") },
                        label = { Text("Forward") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (${project.showProgressBar} && isLoading && progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    val webView = WebView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        @SuppressLint("SetJavaScriptEnabled")
                        settings.javaScriptEnabled = ${project.jsEnabled}
                        settings.domStorageEnabled = ${project.domStorageEnabled}
                        settings.builtInZoomControls = ${project.zoomControlsEnabled}
                        settings.displayZoomControls = false
                        $uaLine

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                                isLoading = newProgress < 100
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                canGoBack = view?.canGoBack() == true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                canGoBack = view?.canGoBack() == true
                                val css = "$customCssEscaped"
                                if (css.isNotBlank()) {
                                    val jsInjectCss = "(function(){var s=document.createElement('style');s.innerText='" + css.replace("'", "\\'") + "';document.head.appendChild(s);})();"
                                    view?.evaluateJavascript(jsInjectCss, null)
                                }
                                val js = "$customJsEscaped"
                                if (js.isNotBlank()) {
                                    view?.evaluateJavascript(js, null)
                                }
                            }

                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val target = request?.url ?: return false
                                if (${project.openExternalInBrowser} && homeHost.isNotEmpty() && target.host != homeHost) {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, target))
                                    return true
                                }
                                return false
                            }

                            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                if (request?.isForMainFrame == true) {
                                    view?.loadUrl("file:///android_asset/offline.html")
                                }
                            }
                        }
                        loadUrl(homeUrl)
                    }
                    webViewRef = webView

                    if (${project.pullToRefreshEnabled}) {
                        SwipeRefreshLayout(context).apply {
                            addView(webView)
                            setOnRefreshListener {
                                webView.reload()
                                isRefreshing = false
                            }
                        }
                    } else {
                        webView
                    }
                }
            )
        }
    }
}
"""
    }

    private fun generateGithubWorkflow(slug: String): String = """name: Build Web2APK Debug & Release APK

on:
  push:
    branches: [ main ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'
      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4
      - name: Build Debug APK
        run: gradle assembleDebug
      - name: Upload $slug APK
        uses: actions/upload-artifact@v4
        with:
          name: $slug-debug-apk
          path: app/build/outputs/apk/debug/*.apk
"""

    private fun generateReadme(project: WebProject, pkg: String): String = """# ${project.appName}

Generated by **Web2APK Studio**.

- **Target URL**: `${WebProject.normalizeUrl(project.websiteUrl)}`
- **Package ID**: `$pkg`
- **Version**: `${project.versionName}` (`${project.versionCode}`)
- **Chrome Mode**: `${project.chromeModeEnum.label}`

## Build APK Locally
1. Unzip this project and open it in **Android Studio** (or run `gradle assembleDebug` with JDK 17 + Android SDK 35).
2. Your compiled APK will be output to `app/build/outputs/apk/debug/app-debug.apk`.

## Build APK in Cloud (GitHub Actions)
Push this directory to a GitHub repository with `.github/workflows/build-apk.yml` enabled. GitHub Actions will automatically compile and upload the `.apk` artifact.
"""

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "\\'")

    private fun escapeKotlinString(input: String): String =
        input.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("$", "\\$")
            .replace("\n", "\\n")
            .replace("\r", "")
}
