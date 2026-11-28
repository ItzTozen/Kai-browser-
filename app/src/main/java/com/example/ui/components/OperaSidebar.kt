package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BookmarkItem
import com.example.ui.BrowserSheet

@Composable
fun OperaSidebar(
    visible: Boolean,
    pinnedBookmarks: List<BookmarkItem>,
    activeSheet: BrowserSheet,
    onGoHome: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenSheet: (BrowserSheet) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = visible, modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp)
                .width(58.dp)
                .fillMaxHeight()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    RoundedCornerShape(26.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SidebarToolButton(
                        icon = Icons.Rounded.Home,
                        label = "Start Page",
                        selected = false,
                        testTag = "sidebar_home_btn",
                        onClick = onGoHome
                    )
                    SidebarToolButton(
                        icon = Icons.Rounded.Bookmark,
                        label = "Shortcuts",
                        selected = activeSheet == BrowserSheet.BOOKMARKS,
                        testTag = "sidebar_bookmarks_btn",
                        onClick = { onOpenSheet(BrowserSheet.BOOKMARKS) }
                    )
                    SidebarToolButton(
                        icon = Icons.Rounded.Extension,
                        label = "Extensions",
                        selected = activeSheet == BrowserSheet.EXTENSIONS,
                        testTag = "sidebar_extensions_btn",
                        onClick = { onOpenSheet(BrowserSheet.EXTENSIONS) }
                    )
                    SidebarToolButton(
                        icon = Icons.Rounded.Download,
                        label = "Downloads",
                        selected = activeSheet == BrowserSheet.DOWNLOADS,
                        testTag = "sidebar_downloads_btn",
                        onClick = { onOpenSheet(BrowserSheet.DOWNLOADS) }
                    )
                    SidebarToolButton(
                        icon = Icons.Rounded.Key,
                        label = "Password Vault",
                        selected = activeSheet == BrowserSheet.PASSWORDS,
                        testTag = "sidebar_passwords_btn",
                        onClick = { onOpenSheet(BrowserSheet.PASSWORDS) }
                    )
                    SidebarToolButton(
                        icon = Icons.Rounded.CloudSync,
                        label = "History & PC Sync",
                        selected = activeSheet == BrowserSheet.HISTORY_SYNC,
                        testTag = "sidebar_sync_btn",
                        onClick = { onOpenSheet(BrowserSheet.HISTORY_SYNC) }
                    )
                }

                if (pinnedBookmarks.isNotEmpty()) {
                    HorizontalDivider(
                        modifier = Modifier.width(30.dp).padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(pinnedBookmarks.take(6), key = { it.id }) { item ->
                            val badgeColor = parseHexSafe(item.accentHex, MaterialTheme.colorScheme.primary)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(badgeColor.copy(alpha = 0.2f))
                                    .border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                    .clickable { onOpenUrl(item.url) }
                                    .testTag("sidebar_pin_${item.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item.title.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                }

                SidebarToolButton(
                    icon = Icons.Rounded.Tune,
                    label = "Profile & Theme",
                    selected = activeSheet == BrowserSheet.SETTINGS_PROFILE,
                    testTag = "sidebar_settings_btn",
                    onClick = { onOpenSheet(BrowserSheet.SETTINGS_PROFILE) }
                )
            }
        }
    }
}

@Composable
private fun SidebarToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

fun parseHexSafe(hex: String, fallback: Color): Color {
    return try {
        val clean = hex.removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000 or value)
            8 -> Color(value)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
