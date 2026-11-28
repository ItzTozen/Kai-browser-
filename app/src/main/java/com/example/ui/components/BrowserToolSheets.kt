package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BrowserTab
import com.example.model.DownloadItem
import com.example.model.DownloadStatus
import com.example.model.ReaderArticle
import com.example.model.SystemTelemetry
import com.example.ui.theme.IncognitoViolet
import com.example.ui.theme.ShieldEmerald

@Composable
fun TabsSheetContent(
    tabs: List<BrowserTab>,
    activeTabId: String,
    telemetry: SystemTelemetry,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onHibernateTab: (String) -> Unit,
    onSleepAllInactive: () -> Unit,
    onNewTab: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "تب‌های باز (${tabs.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "RAM: ${telemetry.appHeapMb}MB • Saved: ${telemetry.estimatedSavedMb}MB • CPU: ${telemetry.cpuLoadPercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = ShieldEmerald
                )
            }
            OutlinedButton(
                onClick = onSleepAllInactive,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("sleep_all_tabs_btn")
            ) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sleep Idle")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onNewTab(false) },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("new_standard_tab_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Tab")
            }
            Button(
                onClick = { onNewTab(true) },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IncognitoViolet),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("new_incognito_tab_btn")
            ) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Incognito")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 154.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
        ) {
            items(tabs, key = { it.id }) { tab ->
                val isActive = tab.id == activeTabId
                val borderColor = when {
                    isActive -> MaterialTheme.colorScheme.primary
                    tab.incognito -> IncognitoViolet.copy(alpha = 0.6f)
                    tab.sleeping -> ShieldEmerald.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                }
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(if (isActive) 2.dp else 1.dp, borderColor, RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onSelectTab(tab.id) }
                        .testTag("tab_card_${tab.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    tab.incognito -> "INCOGNITO"
                                    tab.sleeping -> "SLEEPING"
                                    isActive -> "ACTIVE"
                                    else -> "READY"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    tab.incognito -> IncognitoViolet
                                    tab.sleeping -> ShieldEmerald
                                    isActive -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!tab.sleeping && !tab.url.startsWith("kai://") && !isActive) {
                                    IconButton(
                                        onClick = { onHibernateTab(tab.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Bedtime,
                                            contentDescription = "Sleep tab",
                                            tint = ShieldEmerald,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onCloseTab(tab.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Close tab",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tab.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReaderModeSheetContent(article: ReaderArticle?) {
    var fontSizeSp by remember { mutableFloatStateOf(17f) }
    var paperMode by remember { mutableStateOf("OBSIDIAN") }

    val bgColor = when (paperMode) {
        "PAPER" -> Color(0xFFFAFAFC)
        "SEPIA" -> Color(0xFFF6EFE2)
        else -> Color(0xFF10131C)
    }
    val textColor = when (paperMode) {
        "PAPER" -> Color(0xFF1A1E2E)
        "SEPIA" -> Color(0xFF3A2E21)
        else -> Color(0xFFE7ECF7)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "حالت مطالعه • Reader Mode",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("OBSIDIAN", "SEPIA", "PAPER").forEach { mode ->
                    FilterChip(
                        selected = paperMode == mode,
                        onClick = { paperMode = mode },
                        label = { Text(mode.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Font ${fontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelSmall, color = textColor)
            Spacer(modifier = Modifier.width(10.dp))
            Slider(
                value = fontSizeSp,
                onValueChange = { fontSizeSp = it },
                valueRange = 14f..24f,
                modifier = Modifier.weight(1f)
            )
        }

        if (article == null) {
            Text(
                text = "محتوای متنی قابل استخراج یافت نشد.",
                color = textColor,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = article.title,
                    fontSize = (fontSizeSp + 6f).sp,
                    lineHeight = (fontSizeSp + 12f).sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                if (article.siteName.isNotBlank() || article.byline.isNotBlank()) {
                    Text(
                        text = listOf(article.siteName, article.byline, "${article.readingMinutes} min read")
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium,
                        color = textColor.copy(alpha = 0.65f)
                    )
                }
                article.paragraphs.forEach { para ->
                    Text(
                        text = para,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.6f).sp,
                        color = textColor.copy(alpha = 0.92f)
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadsSheetContent(
    downloads: List<DownloadItem>,
    onStartManualDownload: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpen: (DownloadItem) -> Unit
) {
    var manualUrl by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(
            text = "مدیریت دانلود • Downloads",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = manualUrl,
                onValueChange = { manualUrl = it },
                placeholder = { Text("https://example.com/file.pdf") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (manualUrl.isNotBlank()) {
                        onStartManualDownload(manualUrl)
                        manualUrl = ""
                    }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.height(52.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = "Download URL")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (downloads.isEmpty()) {
            Text(
                text = "هنوز فایلی دانلود نشده است. لینک مستقیم وارد کنید یا از وب دانلود کنید.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 28.dp)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                items(downloads, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.status.name} • ${formatBytes(item.downloadedBytes)}" +
                                            if (item.totalBytes > 0) " / ${formatBytes(item.totalBytes)}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    if (item.status == DownloadStatus.COMPLETED) {
                                        IconButton(onClick = { onOpen(item) }) {
                                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Open file")
                                        }
                                    }
                                    if (item.status == DownloadStatus.DOWNLOADING) {
                                        IconButton(onClick = { onCancel(item.id) }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Cancel download")
                                        }
                                    } else {
                                        IconButton(onClick = { onDelete(item.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete download")
                                        }
                                    }
                                }
                            }
                            if (item.status == DownloadStatus.DOWNLOADING) {
                                Spacer(modifier = Modifier.height(6.dp))
                                if (item.totalBytes > 0) {
                                    LinearProgressIndicator(
                                        progress = { (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddBookmarkDialog(
    initialTitle: String,
    initialUrl: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, url: String, category: String, pinnedToSidebar: Boolean, accentHex: String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }
    var category by remember { mutableStateOf("Speed Dial") }
    var pinToSidebar by remember { mutableStateOf(true) }
    val swatches = listOf("#FF3D68", "#00E5FF", "#A855F7", "#10B981", "#F59E0B")
    var chosenHex by remember { mutableStateOf(swatches.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("افزودن میانبر • Add Shortcut") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (Work, Media, Speed Dial)") },
                    singleLine = true
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    swatches.forEach { hex ->
                        val color = parseHexSafe(hex, MaterialTheme.colorScheme.primary)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    if (chosenHex == hex) 2.5.dp else 0.dp,
                                    Color.White,
                                    CircleShape
                                )
                                .clickable { chosenHex = hex }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pinToSidebar, onCheckedChange = { pinToSidebar = it })
                    Text("Pin to Opera Sidebar")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && url.isNotBlank()) {
                        onConfirm(title, url, category, pinToSidebar, chosenHex)
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    return "%.2f MB".format(mb)
}
