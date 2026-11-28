package com.example.model

import android.os.Bundle
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AccentTheme(
    val labelEn: String,
    val labelFa: String,
    val primaryHex: String,
    val primaryColorValue: Long,
    val secondaryColorValue: Long
) {
    CRIMSON("Crimson GX", "زرشکی نئون", "#FF3D68", 0xFFFF3D68, 0xFF00E5FF),
    CYAN("Electric Cyan", "آبی فیروزه‌ای", "#00E5FF", 0xFF00E5FF, 0xFFFF3D68),
    AMETHYST("Velvet Violet", "بنفش مخملی", "#A855F7", 0xFFA855F7, 0xFF38BDF8),
    EMERALD("Mint Matrix", "سبز زمردی", "#10B981", 0xFF10B981, 0xFF06B6D4),
    AMBER("Solar Amber", "کهربایی گرم", "#F59E0B", 0xFFF59E0B, 0xFFFB7185),
    ROSE("Pinterest Rose", "رز پینترستی", "#F43F5E", 0xFFF43F5E, 0xFFC084FC);

    companion object {
        fun fromRaw(raw: String?): AccentTheme =
            entries.firstOrNull { it.name == raw } ?: CRIMSON
    }
}

enum class AppFontChoice(
    val labelEn: String,
    val labelFa: String,
    val cssStack: String
) {
    VAZIRMATN("Vazirmatn (RTL+EN)", "وزیرمتن (فارسی + انگلیسی)", "'Vazirmatn', system-ui, sans-serif"),
    PLUS_JAKARTA("Plus Jakarta Sans", "پلاس جاکارتا", "'Plus Jakarta Sans', system-ui, sans-serif"),
    SPACE_GROTESK("Space Grotesk", "اسپیس گروتسک", "'Space Grotesk', system-ui, sans-serif"),
    JETBRAINS_MONO("JetBrains Mono", "جت‌برینز مونو", "'JetBrains Mono', monospace");

    companion object {
        fun fromRaw(raw: String?): AppFontChoice =
            entries.firstOrNull { it.name == raw } ?: VAZIRMATN
    }
}

enum class SearchEngine(
    val displayName: String,
    val queryTemplate: String,
    val homeUrl: String,
    val badgeColor: Long
) {
    GOOGLE("Google", "https://www.google.com/search?q=%s", "https://www.google.com", 0xFF4285F4),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com", 0xFFDE5833),
    BING("Bing", "https://www.bing.com/search?q=%s", "https://www.bing.com", 0xFF008373),
    BRAVE("Brave Search", "https://search.brave.com/search?q=%s", "https://search.brave.com", 0xFFFB542B),
    STARTPAGE("Startpage", "https://www.startpage.com/do/search?q=%s", "https://www.startpage.com", 0xFF6573FF),
    ECOSIA("Ecosia", "https://www.ecosia.org/search?q=%s", "https://www.ecosia.org", 0xFF36A156),
    WIKIPEDIA("Wikipedia", "https://en.wikipedia.org/wiki/Special:Search?search=%s", "https://www.wikipedia.org", 0xFF636466),
    YOUTUBE("YouTube", "https://www.youtube.com/results?search_query=%s", "https://www.youtube.com", 0xFFFF0033);

    companion object {
        fun fromRaw(raw: String?): SearchEngine =
            entries.firstOrNull { it.name == raw } ?: GOOGLE
    }
}

enum class LayoutDirectionMode(val labelEn: String, val labelFa: String) {
    AUTO("Auto (System)", "خودکار (سیستم)"),
    RTL("RTL (راست‌به‌چپ)", "راست‌به‌چپ (RTL)"),
    LTR("LTR (Left-to-Right)", "چپ‌به‌راست (LTR)");

    companion object {
        fun fromRaw(raw: String?): LayoutDirectionMode =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Kai Explorer",
    val email: String = "",
    val accentTheme: String = AccentTheme.CRIMSON.name,
    val appFont: String = AppFontChoice.VAZIRMATN.name,
    val searchEngine: String = SearchEngine.GOOGLE.name,
    val layoutDir: String = LayoutDirectionMode.AUTO.name,
    val adBlockEnabled: Boolean = true,
    val httpsOnlyEnabled: Boolean = true,
    val dnsLeakProtection: Boolean = true,
    val webRtcBlockEnabled: Boolean = true,
    val sleepTabsAfterMinutes: Long = 5L,
    val injectFontToWeb: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookmarkItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val category: String = "Speed Dial",
    val pinnedToSidebar: Boolean = false,
    val accentHex: String = "#FF3D68",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val searchQuery: String = "",
    val engineName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedCredential(
    @DocumentId val id: String = "",
    val userId: String = "",
    val siteName: String = "",
    val siteUrl: String = "",
    val username: String = "",
    val secretValue: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BrowserExtension(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val scriptBody: String = "",
    val enabled: Boolean = true,
    val matchHost: String = "*",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class BrowserTab(
    val id: String,
    val title: String = "New Tab",
    val url: String = "kai://home",
    val incognito: Boolean = false,
    val sleeping: Boolean = false,
    val loading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val blockedCount: Int = 0,
    val httpErrorCode: Int? = null,
    val httpErrorMessage: String? = null,
    val errorUrl: String? = null,
    val lastActiveAt: Long = System.currentTimeMillis(),
    val savedWebState: Bundle? = null
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadItem(
    val id: String,
    val fileName: String,
    val url: String,
    val mimeType: String = "application/octet-stream",
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val localFilePath: String = "",
    val errorMessage: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class ReaderArticle(
    val title: String,
    val byline: String,
    val siteName: String,
    val paragraphs: List<String>,
    val readingMinutes: Int
)

data class SystemTelemetry(
    val usedRamMb: Int = 0,
    val totalRamMb: Int = 0,
    val appHeapMb: Int = 0,
    val sleepingTabCount: Int = 0,
    val estimatedSavedMb: Int = 0,
    val trackersBlockedTotal: Int = 0,
    val cpuLoadPercent: Int = 0
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
