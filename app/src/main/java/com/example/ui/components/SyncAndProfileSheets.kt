package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AccentTheme
import com.example.model.AppFontChoice
import com.example.model.BookmarkItem
import com.example.model.BrowserExtension
import com.example.model.HistoryEntry
import com.example.model.LayoutDirectionMode
import com.example.model.SavedCredential
import com.example.model.SearchEngine
import com.example.model.UserProfile
import com.example.ui.theme.ShieldEmerald
import kotlin.math.roundToLong

@Composable
fun BookmarksSheetContent(
    bookmarks: List<BookmarkItem>,
    onOpenUrl: (String) -> Unit,
    onTogglePin: (BookmarkItem) -> Unit,
    onDelete: (String) -> Unit,
    onAddClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "نشانک‌ها و سایدبار • Shortcuts",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Button(onClick = onAddClick, shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 400.dp)
        ) {
            items(bookmarks, key = { it.id }) { bm ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenUrl(bm.url) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bm.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = bm.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onTogglePin(bm) }) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Toggle sidebar pin",
                                tint = if (bm.pinnedToSidebar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDelete(bm.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete bookmark")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PasswordsVaultSheetContent(
    credentials: List<SavedCredential>,
    revealPassword: (SavedCredential) -> String,
    onSaveCredential: (siteName: String, siteUrl: String, username: String, password: String, notes: String) -> Unit,
    onDeleteCredential: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var revealedIds by remember { mutableStateOf(setOf<String>()) }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("گاوصندوق رمزها • Password Vault", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("AES-256-GCM Encrypted Cloud Sync", style = MaterialTheme.typography.labelSmall, color = ShieldEmerald)
            }
            Button(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("add_password_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (credentials.isEmpty()) {
            Text(
                text = "هیچ رمزی ذخیره نشده است. رمزهای شما رمزنگاری و روی تمام دستگاه‌ها همگام‌سازی می‌شوند.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 26.dp)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
            ) {
                items(credentials, key = { it.id }) { item ->
                    val isVisible = revealedIds.contains(item.id)
                    val plain = remember(item.id, isVisible) {
                        if (isVisible) revealPassword(item) else "••••••••••"
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.siteName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(item.username, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                Text(plain, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                revealedIds = if (isVisible) revealedIds - item.id else revealedIds + item.id
                            }) {
                                Icon(
                                    if (isVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Reveal password"
                                )
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(revealPassword(item)))
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy password")
                            }
                            IconButton(onClick = { onDeleteCredential(item.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete credential")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var siteName by remember { mutableStateOf("") }
        var siteUrl by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("ذخیره رمز جدید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = siteName, onValueChange = { siteName = it }, label = { Text("Site Name") }, singleLine = true)
                    OutlinedTextField(value = siteUrl, onValueChange = { siteUrl = it }, label = { Text("URL") }, singleLine = true)
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username / Email") }, singleLine = true)
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (siteName.isNotBlank() && siteUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
                        onSaveCredential(siteName, siteUrl, username, password, notes)
                        showAddDialog = false
                    }
                }) { Text("Encrypt & Sync") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ExtensionsSheetContent(
    extensions: List<BrowserExtension>,
    onToggleExtension: (BrowserExtension) -> Unit,
    onAddExtension: (name: String, desc: String, scriptBody: String, matchHost: String) -> Unit,
    onDeleteExtension: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("افزونه‌ها و اسکریپت‌ها • Extensions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Chrome-style JS/CSS Userscripts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Button(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("add_extension_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Install JS")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 400.dp)
        ) {
            items(extensions, key = { it.id }) { ext ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ext.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(ext.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Scope: ${ext.matchHost}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Switch(checked = ext.enabled, onCheckedChange = { onToggleExtension(ext) })
                        IconButton(onClick = { onDeleteExtension(ext.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete extension")
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var host by remember { mutableStateOf("*") }
        var script by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("نصب افزونه جدید (Userscript)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Extension Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true)
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host (* or domain.com)") }, singleLine = true)
                    OutlinedTextField(
                        value = script,
                        onValueChange = { script = it },
                        label = { Text("JavaScript / CSS Injector") },
                        minLines = 3,
                        maxLines = 6
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && script.isNotBlank()) {
                        onAddExtension(name, desc, script, host)
                        showAddDialog = false
                    }
                }) { Text("Install") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun HistoryAndSyncSheetContent(
    history: List<HistoryEntry>,
    onOpenUrl: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    onExportSyncBundle: () -> String,
    onShowMessage: (String) -> Unit
) {
    var searchFilter by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val filtered = remember(history, searchFilter) {
        if (searchFilter.isBlank()) history
        else history.filter {
            it.title.contains(searchFilter, ignoreCase = true) ||
                it.url.contains(searchFilter, ignoreCase = true) ||
                it.searchQuery.contains(searchFilter, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("تاریخچه و همگام‌سازی سیستم", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Live Cloud Sync (Phone ↔ PC)", style = MaterialTheme.typography.labelSmall, color = ShieldEmerald)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(onExportSyncBundle()))
                        onShowMessage("PC Sync JSON copied to clipboard")
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PC Bundle")
                }
                TextButton(onClick = onClearAll) { Text("Clear") }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = searchFilter,
            onValueChange = { searchFilter = it },
            placeholder = { Text("فیلتر سرچ‌ها و سایت‌های بازدید شده...") },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Text(
                text = "تاریخچه‌ای ثبت نشده است.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                items(filtered, key = { it.id }) { entry ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrl(entry.url) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (entry.searchQuery.isNotBlank()) {
                                    Text(
                                        text = "Search (${entry.engineName}): ${entry.searchQuery}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete history entry")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsProfileSheetContent(
    profile: UserProfile,
    darkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onSelectAccent: (AccentTheme) -> Unit,
    onSelectFont: (AppFontChoice) -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onSelectLayoutDirection: (LayoutDirectionMode) -> Unit,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleHttpsOnly: (Boolean) -> Unit,
    onToggleDnsLeak: (Boolean) -> Unit,
    onToggleWebRtcBlock: (Boolean) -> Unit,
    onToggleInjectFontToWeb: (Boolean) -> Unit,
    onUpdateSleepMinutes: (Long) -> Unit,
    onPreview405Page: () -> Unit,
    onSignOut: () -> Unit
) {
    var editingName by remember(profile.displayName) { mutableStateOf(profile.displayName) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Profile Header
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.img_profile_avatar),
                        contentDescription = "User Avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(profile.email.ifBlank { "Google Cloud Sync Active" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = MaterialTheme.colorScheme.error)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = editingName,
                        onValueChange = { editingName = it },
                        label = { Text("Profile Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onUpdateDisplayName(editingName) },
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Save") }
                }
            }
        }

        // Accent Colors & Dark/Light Mode
        Text("رنگ کاربر و ظاهر • User Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentTheme.entries.forEach { theme ->
                val selected = profile.accentTheme == theme.name
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(theme.primaryColorValue).copy(alpha = if (selected) 0.25f else 0.1f),
                    modifier = Modifier
                        .border(
                            if (selected) 2.dp else 1.dp,
                            Color(theme.primaryColorValue),
                            RoundedCornerShape(50)
                        )
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelectAccent(theme) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(theme.primaryColorValue))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(theme.labelEn, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        SettingToggleRow("Dark Obsidian Mode", "حالت شب مخملی", darkMode, { onToggleDarkMode() })

        // Font Switcher + Inject into Web
        Text("تعویض فونت • Typography", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFontChoice.entries.forEach { font ->
                FilterChip(
                    selected = profile.appFont == font.name,
                    onClick = { onSelectFont(font) },
                    label = { Text(font.labelEn) }
                )
            }
        }
        SettingToggleRow(
            "Apply Font to Web & Search",
            "اعمال فونت دلخواه روی سایت‌ها و موتور جستجو",
            profile.injectFontToWeb,
            onToggleInjectFontToWeb
        )

        // RTL & LTR Layout
        Text("جهت نمایش • RTL / LTR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LayoutDirectionMode.entries.forEach { mode ->
                FilterChip(
                    selected = profile.layoutDir == mode.name,
                    onClick = { onSelectLayoutDirection(mode) },
                    label = { Text(mode.labelFa) }
                )
            }
        }

        // Default Search Engine
        Text("موتور جستجو • Search Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchEngine.entries.forEach { engine ->
                FilterChip(
                    selected = profile.searchEngine == engine.name,
                    onClick = { onSelectSearchEngine(engine) },
                    label = { Text(engine.displayName) }
                )
            }
        }

        // Security, Anti-Leak & Performance
        Text("امنیت و ضدنشت • Security & GX Performance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        SettingToggleRow("Ad & Tracker Blocker", "مسدودسازی تبلیغات و ردیاب‌ها", profile.adBlockEnabled, onToggleAdBlock)
        SettingToggleRow("HTTPS-Only Upgrade", "ارتقای اجباری اتصال به HTTPS", profile.httpsOnlyEnabled, onToggleHttpsOnly)
        SettingToggleRow("VPN No-Leak: WebRTC Shield", "جلوگیری از نشت IP واقعی در وی‌پی‌ان", profile.webRtcBlockEnabled, onToggleWebRtcBlock)
        SettingToggleRow("Strict Referrer & DNT Privacy", "مسدودسازی کوکی شخص ثالث و هدر DNT", profile.dnsLeakProtection, onToggleDnsLeak)

        Column {
            Text(
                text = "Auto-Sleep Inactive Tabs: ${profile.sleepTabsAfterMinutes} min",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Slider(
                value = profile.sleepTabsAfterMinutes.toFloat(),
                onValueChange = { onUpdateSleepMinutes(it.roundToLong()) },
                valueRange = 0f..30f,
                steps = 5
            )
        }

        OutlinedButton(
            onClick = onPreview405Page,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("preview_405_btn")
        ) {
            Text("نمایش صفحه 405 اختصاصی • Preview Custom 405 Page")
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
