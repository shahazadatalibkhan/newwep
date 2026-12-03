package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class ChromeMode(val label: String) {
    FULLSCREEN("Fullscreen"),
    TOP_BAR("Top Bar"),
    BOTTOM_NAV("Bottom Nav");

    companion object {
        fun fromRaw(raw: String?): ChromeMode =
            entries.firstOrNull { it.name == raw } ?: TOP_BAR
    }
}

enum class OrientationMode(val label: String) {
    AUTO("Auto"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape");

    companion object {
        fun fromRaw(raw: String?): OrientationMode =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class UserAgentMode(val label: String) {
    MOBILE("Android Mobile"),
    DESKTOP("Desktop Chrome"),
    CUSTOM("Custom");

    companion object {
        fun fromRaw(raw: String?): UserAgentMode =
            entries.firstOrNull { it.name == raw } ?: MOBILE
    }
}

enum class WrapperPermission(
    val manifestName: String,
    val label: String,
    val description: String,
    val required: Boolean = false,
) {
    INTERNET("INTERNET", "Internet Access", "Required to load websites and web apps.", required = true),
    ACCESS_NETWORK_STATE("ACCESS_NETWORK_STATE", "Network State", "Detect offline status to display fallback page."),
    ACCESS_COARSE_LOCATION("ACCESS_COARSE_LOCATION", "Approximate Location", "Allow HTML5 geolocation API requests."),
    CAMERA("CAMERA", "Camera Access", "Enable WebRTC and camera file inputs inside WebView."),
    POST_NOTIFICATIONS("POST_NOTIFICATIONS", "Notifications", "Allow local download or status notifications."),
    VIBRATE("VIBRATE", "Haptics & Vibration", "Support navigator.vibrate() web calls."),
}

@Keep
@IgnoreExtraProperties
data class WebProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appName: String = "My Web App",
    val packageName: String = "com.web2apk.myapp",
    val websiteUrl: String = "https://example.com",
    val description: String = "",
    val versionName: String = "1.0.0",
    val versionCode: Long = 1L,
    val primaryColorHex: String = "#00D2B8",
    val chromeMode: String = ChromeMode.TOP_BAR.name,
    val orientationMode: String = OrientationMode.AUTO.name,
    val userAgentMode: String = UserAgentMode.MOBILE.name,
    val customUserAgent: String = "",
    val jsEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val pullToRefreshEnabled: Boolean = true,
    val showProgressBar: Boolean = true,
    val zoomControlsEnabled: Boolean = false,
    val openExternalInBrowser: Boolean = true,
    val customCss: String = "",
    val customJs: String = "",
    val offlineHtml: String = DEFAULT_OFFLINE_HTML,
    val faviconUrl: String? = null,
    val permissions: List<String> = listOf("INTERNET", "ACCESS_NETWORK_STATE"),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val chromeModeEnum: ChromeMode get() = ChromeMode.fromRaw(chromeMode)
    val orientationModeEnum: OrientationMode get() = OrientationMode.fromRaw(orientationMode)
    val userAgentModeEnum: UserAgentMode get() = UserAgentMode.fromRaw(userAgentMode)

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val cleanPermissions = permissions.distinct().ifEmpty { listOf("INTERNET") }.take(10)
        val raw = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "appName" to appName.trim().take(30),
            "packageName" to packageName.trim().lowercase().take(100),
            "websiteUrl" to normalizeUrl(websiteUrl).take(500),
            "description" to description.trim().take(300),
            "versionName" to versionName.trim().ifEmpty { "1.0.0" }.take(20),
            "versionCode" to versionCode.coerceIn(1L, 999999L),
            "primaryColorHex" to normalizeColorHex(primaryColorHex),
            "chromeMode" to ChromeMode.fromRaw(chromeMode).name,
            "orientationMode" to OrientationMode.fromRaw(orientationMode).name,
            "userAgentMode" to UserAgentMode.fromRaw(userAgentMode).name,
            "customUserAgent" to customUserAgent.trim().take(300),
            "jsEnabled" to jsEnabled,
            "domStorageEnabled" to domStorageEnabled,
            "pullToRefreshEnabled" to pullToRefreshEnabled,
            "showProgressBar" to showProgressBar,
            "zoomControlsEnabled" to zoomControlsEnabled,
            "openExternalInBrowser" to openExternalInBrowser,
            "customCss" to customCss.take(8000),
            "customJs" to customJs.take(8000),
            "offlineHtml" to offlineHtml.take(8000),
            "faviconUrl" to faviconUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            "permissions" to cleanPermissions,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val cleanPermissions = permissions.distinct().ifEmpty { listOf("INTERNET") }.take(10)
        val raw = mutableMapOf<String, Any?>(
            "appName" to appName.trim().take(30),
            "packageName" to packageName.trim().lowercase().take(100),
            "websiteUrl" to normalizeUrl(websiteUrl).take(500),
            "description" to description.trim().take(300),
            "versionName" to versionName.trim().ifEmpty { "1.0.0" }.take(20),
            "versionCode" to versionCode.coerceIn(1L, 999999L),
            "primaryColorHex" to normalizeColorHex(primaryColorHex),
            "chromeMode" to ChromeMode.fromRaw(chromeMode).name,
            "orientationMode" to OrientationMode.fromRaw(orientationMode).name,
            "userAgentMode" to UserAgentMode.fromRaw(userAgentMode).name,
            "customUserAgent" to customUserAgent.trim().take(300),
            "jsEnabled" to jsEnabled,
            "domStorageEnabled" to domStorageEnabled,
            "pullToRefreshEnabled" to pullToRefreshEnabled,
            "showProgressBar" to showProgressBar,
            "zoomControlsEnabled" to zoomControlsEnabled,
            "openExternalInBrowser" to openExternalInBrowser,
            "customCss" to customCss.take(8000),
            "customJs" to customJs.take(8000),
            "offlineHtml" to offlineHtml.take(8000),
            "faviconUrl" to faviconUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            "permissions" to cleanPermissions,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    companion object {
        val PACKAGE_REGEX = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
        val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6,8}$")

        const val DEFAULT_OFFLINE_HTML = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Offline</title>
  <style>
    body { margin: 0; font-family: system-ui, sans-serif; background: #0B132B; color: #F1F5F9; display: flex; min-height: 100vh; align-items: center; justify-content: center; text-align: center; padding: 24px; }
    .card { max-width: 320px; padding: 28px; border-radius: 20px; background: #162038; border: 1px solid #2D3B5E; }
    h1 { font-size: 20px; margin: 0 0 8px; }
    p { font-size: 14px; color: #94A3B8; margin: 0 0 20px; line-height: 1.5; }
    button { background: #00D2B8; color: #003730; border: none; border-radius: 12px; padding: 12px 20px; font-weight: 700; font-size: 14px; cursor: pointer; }
  </style>
</head>
<body>
  <div class="card">
    <h1>You are offline</h1>
    <p>Check your internet connection and tap retry to reload the app.</p>
    <button onclick="window.location.reload()">Try Again</button>
  </div>
</body>
</html>"""

        fun isValidPackageName(pkg: String): Boolean =
            pkg.length in 3..100 && PACKAGE_REGEX.matches(pkg)

        fun normalizeColorHex(hex: String): String {
            val trimmed = hex.trim()
            val withHash = if (trimmed.startsWith("#")) trimmed else "#$trimmed"
            return if (HEX_COLOR_REGEX.matches(withHash)) withHash.uppercase() else "#00D2B8"
        }

        fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return "https://example.com"
            return if (
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("data:", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }

        fun validateForSave(project: WebProject): String? {
            val name = project.appName.trim()
            if (name.isEmpty() || name.length > 30) {
                return "App name must be between 1 and 30 characters."
            }
            val pkg = project.packageName.trim().lowercase()
            if (!isValidPackageName(pkg)) {
                return "Package ID must use lowercase reverse-DNS format (e.g., com.example.myapp)."
            }
            val url = normalizeUrl(project.websiteUrl)
            if (url.length > 500) {
                return "Website URL must be 500 characters or fewer."
            }
            if (project.versionCode !in 1L..999999L) {
                return "Version code must be between 1 and 999999."
            }
            if (project.versionName.trim().isEmpty() || project.versionName.trim().length > 20) {
                return "Version name must be 1 to 20 characters."
            }
            return null
        }

        fun starterPresets(): List<WebProject> = listOf(
            WebProject(
                id = "",
                appName = "Wikipedia Mobile",
                packageName = "com.web2apk.wikipedia",
                websiteUrl = "https://en.m.wikipedia.org",
                description = "Fast encyclopedia reader with clean top progress bar and offline fallback.",
                primaryColorHex = "#0EA5E9",
                chromeMode = ChromeMode.TOP_BAR.name,
                pullToRefreshEnabled = true,
                showProgressBar = true,
            ),
            WebProject(
                id = "",
                appName = "Developer Docs",
                packageName = "com.web2apk.devdocs",
                websiteUrl = "https://developer.android.com",
                description = "Fullscreen documentation wrapper with desktop user-agent toggle and zoom.",
                primaryColorHex = "#00D2B8",
                chromeMode = ChromeMode.BOTTOM_NAV.name,
                zoomControlsEnabled = true,
                pullToRefreshEnabled = true,
            ),
            WebProject(
                id = "",
                appName = "GitHub Mobile",
                packageName = "com.web2apk.gitmobile",
                websiteUrl = "https://github.com",
                description = "Repository browser wrapped with pull-to-refresh and custom dark scrollbar CSS.",
                primaryColorHex = "#6366F1",
                chromeMode = ChromeMode.TOP_BAR.name,
                customCss = "::-webkit-scrollbar { width: 4px; }",
            ),
        )
    }
}
