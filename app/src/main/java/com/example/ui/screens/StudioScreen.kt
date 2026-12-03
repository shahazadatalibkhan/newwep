package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.ChromeMode
import com.example.model.OrientationMode
import com.example.model.UserAgentMode
import com.example.model.WebProject
import com.example.model.WrapperPermission
import com.example.ui.theme.BrandColorPresets
import com.example.ui.theme.MonoCodeStyle
import com.example.viewmodel.SiteInspectState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    draft: WebProject,
    inspectorState: SiteInspectState,
    isSaving: Boolean,
    onUpdateDraft: ((WebProject) -> WebProject) -> Unit,
    onInspectUrl: () -> Unit,
    onSaveProject: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pkgValid = WebProject.isValidPackageName(draft.packageName.trim().lowercase())
    val nameValid = draft.appName.trim().length in 1..30

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Live Site Inspector Card
            SectionCard(title = "1. Target Website & Live Inspector") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = draft.websiteUrl,
                        onValueChange = { url -> onUpdateDraft { it.copy(websiteUrl = url) } },
                        label = { Text("Website URL") },
                        placeholder = { Text("https://example.com") },
                        leadingIcon = { Icon(Icons.Default.Language, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_url_input"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onInspectUrl,
                        enabled = inspectorState !is SiteInspectState.Inspecting,
                        modifier = Modifier.testTag("inspect_url_button"),
                    ) {
                        if (inspectorState is SiteInspectState.Inspecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Inspecting...")
                        } else {
                            Icon(Icons.Default.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Auto-Detect Site & PWA")
                        }
                    }

                    if (!draft.faviconUrl.isNullOrBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AsyncImage(
                                    model = draft.faviconUrl,
                                    contentDescription = "Detected website favicon",
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                }

                when (inspectorState) {
                    is SiteInspectState.Inspected -> {
                        val info = inspectorState.result
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Detected: ${info.title} (HTTP ${info.httpStatusCode})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (info.pwaManifestFound) {
                                        "PWA manifest.json found (${info.pwaDisplayMode ?: "browser"})"
                                    } else {
                                        "HTML metadata & favicon extracted"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    is SiteInspectState.Failed -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = inspectorState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    else -> Unit
                }
            }

            // 2. Android App Identity
            SectionCard(title = "2. Android App Identity") {
                OutlinedTextField(
                    value = draft.appName,
                    onValueChange = { v -> onUpdateDraft { it.copy(appName = v.take(30)) } },
                    label = { Text("App Launcher Name (${draft.appName.trim().length}/30)") },
                    isError = !nameValid,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_app_name_input"),
                )

                OutlinedTextField(
                    value = draft.packageName,
                    onValueChange = { v -> onUpdateDraft { it.copy(packageName = v.lowercase().replace(" ", "")) } },
                    label = { Text("Package ID (applicationId)") },
                    placeholder = { Text("com.web2apk.myapp") },
                    isError = !pkgValid,
                    supportingText = {
                        Text(
                            text = if (pkgValid) "Valid Android reverse-DNS package ID" else "Use lowercase reverse-DNS format (e.g., com.domain.app)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    textStyle = MonoCodeStyle,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_package_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = draft.versionName,
                        onValueChange = { v -> onUpdateDraft { it.copy(versionName = v.take(20)) } },
                        label = { Text("Version Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = draft.versionCode.toString(),
                        onValueChange = { v ->
                            val parsed = v.filter { it.isDigit() }.toLongOrNull() ?: 1L
                            onUpdateDraft { it.copy(versionCode = parsed.coerceIn(1L, 999999L)) }
                        },
                        label = { Text("Version Code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(
                    value = draft.description,
                    onValueChange = { v -> onUpdateDraft { it.copy(description = v.take(300)) } },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 3. Appearance & Chrome
            SectionCard(title = "3. Theme, Chrome & Orientation") {
                Text("Brand Accent Color", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandColorPresets.forEach { hex ->
                        val selected = draft.primaryColorHex.equals(hex, ignoreCase = true)
                        val swatchColor = parseColorSafe(hex)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { onUpdateDraft { it.copy(primaryColorHex = hex) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected color $hex",
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = draft.primaryColorHex,
                    onValueChange = { hex -> onUpdateDraft { it.copy(primaryColorHex = hex.take(9)) } },
                    label = { Text("Custom Hex Color (#RRGGBB)") },
                    textStyle = MonoCodeStyle,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Navigation Chrome", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChromeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = draft.chromeModeEnum == mode,
                            onClick = { onUpdateDraft { it.copy(chromeMode = mode.name) } },
                            label = { Text(mode.label) },
                        )
                    }
                }

                Text("Orientation Lock", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OrientationMode.entries.forEach { mode ->
                        FilterChip(
                            selected = draft.orientationModeEnum == mode,
                            onClick = { onUpdateDraft { it.copy(orientationMode = mode.name) } },
                            label = { Text(mode.label) },
                        )
                    }
                }

                StudioToggleRow(
                    title = "Show Loading Progress Bar",
                    subtitle = "Display top linear progress bar while pages load",
                    checked = draft.showProgressBar,
                    onCheckedChange = { c -> onUpdateDraft { it.copy(showProgressBar = c) } },
                )
                StudioToggleRow(
                    title = "Pull-to-Refresh Gesture",
                    subtitle = "Wrap WebView inside SwipeRefreshLayout",
                    checked = draft.pullToRefreshEnabled,
                    onCheckedChange = { c -> onUpdateDraft { it.copy(pullToRefreshEnabled = c) } },
                )
            }

            // 4. WebView Engine & Security
            SectionCard(title = "4. WebView Engine & Behavior") {
                StudioToggleRow(
                    title = "Enable JavaScript",
                    subtitle = "Required for modern SPAs, React, Vue, and interactive sites",
                    checked = draft.jsEnabled,
                    onCheckedChange = { c -> onUpdateDraft { it.copy(jsEnabled = c) } },
                )
                StudioToggleRow(
                    title = "Enable DOM Storage",
                    subtitle = "Persist localStorage and sessionStorage across launches",
                    checked = draft.domStorageEnabled,
                    onCheckedChange = { c -> onUpdateDraft { it.copy(domStorageEnabled = c) } },
                )
                StudioToggleRow(
                    title = "Pinch-to-Zoom Controls",
                    subtitle = "Allow manual magnification inside WebView",
                    checked = draft.zoomControlsEnabled,
                    onCheckedChange = { c -> onUpdateDraft { it.copy(zoomControlsEnabled = c) } },
                )
                StudioToggleRow(
                    title = "Open External Domains in Browser",
                    subtitle = "Launch third-party links outside your main domain via system browser",
                    checked = draft.openExternalInBrowser,
                    onCheckedChange = { c -> onUpdateDraft { it.copy(openExternalInBrowser = c) } },
                )

                Text("User-Agent Header", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UserAgentMode.entries.forEach { ua ->
                        FilterChip(
                            selected = draft.userAgentModeEnum == ua,
                            onClick = { onUpdateDraft { it.copy(userAgentMode = ua.name) } },
                            label = { Text(ua.label) },
                        )
                    }
                }

                if (draft.userAgentModeEnum == UserAgentMode.CUSTOM) {
                    OutlinedTextField(
                        value = draft.customUserAgent,
                        onValueChange = { ua -> onUpdateDraft { it.copy(customUserAgent = ua.take(300)) } },
                        label = { Text("Custom User-Agent String") },
                        textStyle = MonoCodeStyle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 5. CSS / JS Injection & Offline Page
            SectionCard(title = "5. Custom Code Injection & Offline Fallback") {
                OutlinedTextField(
                    value = draft.customCss,
                    onValueChange = { css -> onUpdateDraft { it.copy(customCss = css.take(8000)) } },
                    label = { Text("Inject Custom CSS (onPageFinished)") },
                    placeholder = { Text("header.ads { display: none !important; }") },
                    textStyle = MonoCodeStyle,
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.customJs,
                    onValueChange = { js -> onUpdateDraft { it.copy(customJs = js.take(8000)) } },
                    label = { Text("Inject Custom JavaScript") },
                    placeholder = { Text("console.log('Wrapped by Web2APK');") },
                    textStyle = MonoCodeStyle,
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.offlineHtml,
                    onValueChange = { html -> onUpdateDraft { it.copy(offlineHtml = html.take(8000)) } },
                    label = { Text("Offline Fallback HTML (assets/offline.html)") },
                    textStyle = MonoCodeStyle,
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 6. Android Manifest Permissions
            SectionCard(title = "6. Manifest Permissions") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WrapperPermission.entries.forEach { perm ->
                        val selected = draft.permissions.contains(perm.manifestName) || perm.required
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (!perm.required) {
                                    onUpdateDraft { current ->
                                        val next = if (current.permissions.contains(perm.manifestName)) {
                                            current.permissions.filterNot { it == perm.manifestName }
                                        } else {
                                            (current.permissions + perm.manifestName).distinct().take(10)
                                        }
                                        current.copy(permissions = next.ifEmpty { listOf("INTERNET") })
                                    }
                                }
                            },
                            label = {
                                Text(if (perm.required) "${perm.label} (Required)" else perm.label)
                            },
                        )
                    }
                }
            }

            // Bottom Action Bar
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onSaveProject,
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_project_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Saving to Cloud...")
                        } else {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (draft.id.isBlank()) "Save Build Project" else "Update Saved Project")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenPreview,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_preview_button"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Live Preview")
                        }
                        OutlinedButton(
                            onClick = onOpenExport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_export_button"),
                        ) {
                            Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Code & ZIP")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                MaterialTheme.shapes.large,
            ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            content()
        }
    }
}

@Composable
private fun StudioToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
