package com.example.data

import android.content.Context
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class BrowserSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing cloud sync." }
        return uid
    }

    private fun <T> Flow<T>.guardFirestoreErrors(op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .guardFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observeBookmarks(userId: String): Flow<List<BookmarkItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BookmarkItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .guardFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeHistory(userId: String): Flow<List<HistoryEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/history"
        emitAll(
            db.collection("users").document(uid).collection("history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(150)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(HistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .guardFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observePasswords(userId: String): Flow<List<SavedCredential>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/passwords"
        emitAll(
            db.collection("users").document(uid).collection("passwords")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedCredential::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .guardFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeExtensions(userId: String): Flow<List<BrowserExtension>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/extensions"
        emitAll(
            db.collection("users").document(uid).collection("extensions")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BrowserExtension::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .guardFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun ensureUserInitialized(firebaseUser: FirebaseUser): Result<Unit> {
        val uid = firebaseUser.uid
        val userPath = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch." }
            val userDoc = db.collection("users").document(uid)
            val snap = userDoc.get().await()
            if (!snap.exists()) {
                val safeName = (firebaseUser.displayName?.takeIf { it.isNotBlank() } ?: "Kai Explorer").take(60)
                val safeEmail = (firebaseUser.email ?: "").take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "accentTheme" to AccentTheme.CRIMSON.name,
                    "appFont" to AppFontChoice.VAZIRMATN.name,
                    "searchEngine" to SearchEngine.GOOGLE.name,
                    "layoutDir" to LayoutDirectionMode.AUTO.name,
                    "adBlockEnabled" to true,
                    "httpsOnlyEnabled" to true,
                    "dnsLeakProtection" to true,
                    "webRtcBlockEnabled" to true,
                    "sleepTabsAfterMinutes" to 5L,
                    "injectFontToWeb" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc.set(payload).await()
                seedStarterBookmarksAndExtensions(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    private suspend fun seedStarterBookmarksAndExtensions(uid: String) {
        val starterBookmarks = listOf(
            Triple("Wikipedia", "https://www.wikipedia.org", "#38BDF8") to true,
            Triple("GitHub", "https://github.com", "#A855F7") to true,
            Triple("DuckDuckGo", "https://duckduckgo.com", "#FB7185") to true,
            Triple("Mozilla MDN", "https://developer.mozilla.org", "#FF3D68") to false,
            Triple("Rust Lang", "https://www.rust-lang.org", "#F59E0B") to false,
            Triple("Internet Archive", "https://archive.org", "#10B981") to false
        )
        starterBookmarks.forEachIndexed { index, (triple, pinned) ->
            val id = "starter_bm_${index + 1}"
            val payload = mapOf(
                "userId" to uid,
                "title" to triple.first,
                "url" to triple.second,
                "category" to if (pinned) "Sidebar" else "Speed Dial",
                "pinnedToSidebar" to pinned,
                "accentHex" to triple.third,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("bookmarks").document(id).set(payload).await()
        }

        val starterExtensions = listOf(
            Triple(
                "Midnight OLED Darkener",
                "Applies gentle dark contrast to bright pages",
                "(function(){var s=document.createElement('style');s.id='kai-dark';s.textContent='html{filter:invert(0.92) hue-rotate(180deg);background:#0c0e16;} img,video,picture,canvas{filter:invert(1) hue-rotate(180deg);}';if(!document.getElementById('kai-dark'))document.head.appendChild(s);})();"
            ) to false,
            Triple(
                "Persian RTL Fixer",
                "Improves mixed Farsi/English paragraph directionality",
                "(function(){document.querySelectorAll('p,article,li,h1,h2,h3').forEach(function(el){if(/[\\u0600-\\u06FF]/.test(el.textContent)){el.setAttribute('dir','auto');}});})();"
            ) to true,
            Triple(
                "Cookie Popup Quieter",
                "Hides common obstructive cookie consent overlays",
                "(function(){var s=document.createElement('style');s.textContent='[id*=cookie],[class*=cookie-banner],[class*=consent-banner]{display:none !important;}';document.head.appendChild(s);})();"
            ) to true
        )
        starterExtensions.forEachIndexed { index, (triple, enabled) ->
            val id = "starter_ext_${index + 1}"
            val payload = mapOf(
                "userId" to uid,
                "name" to triple.first,
                "description" to triple.second,
                "scriptBody" to triple.third,
                "enabled" to enabled,
                "matchHost" to "*",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("extensions").document(id).set(payload).await()
        }
    }

    suspend fun updateProfilePreferences(updates: Map<String, Any>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            val sanitized = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(activeUid).update(sanitized).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addBookmark(
        title: String,
        url: String,
        category: String,
        pinnedToSidebar: Boolean,
        accentHex: String
    ): Result<Unit> {
        val cleanTitle = title.trim().take(80)
        val cleanUrl = url.trim().take(1000)
        val cleanCategory = category.trim().ifBlank { "Speed Dial" }.take(40)
        val cleanHex = accentHex.trim().ifBlank { "#FF3D68" }.take(12)
        if (cleanTitle.isBlank() || cleanUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("Title and URL are required"))
        }
        val docId = "bm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        var docPath = "users/unauthenticated/bookmarks/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("bookmarks").document(docId)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "url" to cleanUrl,
                    "category" to cleanCategory,
                    "pinnedToSidebar" to pinnedToSidebar,
                    "accentHex" to cleanHex,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmarkSidebarPin(bookmarkId: String, pinnedToSidebar: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            require(bookmarkId.isNotBlank()) { "Bookmark ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("bookmarks").document(bookmarkId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "pinnedToSidebar" to pinnedToSidebar,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBookmark(bookmarkId: String): Result<Unit> {
        var docPath = "users/unauthenticated/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("bookmarks").document(bookmarkId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordHistory(
        title: String,
        url: String,
        searchQuery: String,
        engineName: String
    ): Result<Unit> {
        val cleanTitle = title.trim().ifBlank { url }.take(150)
        val cleanUrl = url.trim().take(1000)
        if (cleanUrl.isBlank() || cleanUrl.startsWith("kai://")) {
            return Result.success(Unit)
        }
        val docId = "hist_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        var docPath = "users/unauthenticated/history/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("history").document(docId)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "url" to cleanUrl,
                    "searchQuery" to searchQuery.trim().take(200),
                    "engineName" to engineName.trim().take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHistoryEntry(historyId: String): Result<Unit> {
        var docPath = "users/unauthenticated/history/$historyId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("history").document(historyId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllHistory(entries: List<HistoryEntry>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            entries.take(400).forEach { entry ->
                if (entry.id.isNotBlank()) {
                    batch.delete(db.collection("users").document(uid).collection("history").document(entry.id))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/history")
            Result.failure(e)
        }
    }

    suspend fun saveCredential(
        siteName: String,
        siteUrl: String,
        username: String,
        plainPassword: String,
        notes: String
    ): Result<Unit> {
        val cleanSite = siteName.trim().take(100)
        val cleanUrl = siteUrl.trim().take(500)
        val cleanUser = username.trim().take(120)
        if (cleanSite.isBlank() || cleanUrl.isBlank() || cleanUser.isBlank() || plainPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("All credential fields are required"))
        }
        val docId = "pw_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        var docPath = "users/unauthenticated/passwords/$docId"
        return try {
            val uid = requireUserId()
            val encrypted = VaultCrypto.encrypt(plainPassword, uid).take(500)
            val docRef = db.collection("users").document(uid).collection("passwords").document(docId)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "siteName" to cleanSite,
                    "siteUrl" to cleanUrl,
                    "username" to cleanUser,
                    "secretValue" to encrypted,
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCredential(passwordId: String): Result<Unit> {
        var docPath = "users/unauthenticated/passwords/$passwordId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("passwords").document(passwordId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExtension(
        name: String,
        description: String,
        scriptBody: String,
        matchHost: String
    ): Result<Unit> {
        val cleanName = name.trim().take(60)
        val cleanScript = scriptBody.trim().take(8000)
        val cleanHost = matchHost.trim().ifBlank { "*" }.take(120)
        if (cleanName.isBlank() || cleanScript.isBlank()) {
            return Result.failure(IllegalArgumentException("Extension name and script are required"))
        }
        val docId = "ext_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        var docPath = "users/unauthenticated/extensions/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("extensions").document(docId)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "description" to description.trim().take(200),
                    "scriptBody" to cleanScript,
                    "enabled" to true,
                    "matchHost" to cleanHost,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleExtension(extensionId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/extensions/$extensionId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("extensions").document(extensionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExtension(extensionId: String): Result<Unit> {
        var docPath = "users/unauthenticated/extensions/$extensionId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("extensions").document(extensionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
