package com.epannxd.animein.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.serialization.Serializable

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Penonton",
    val photoUrl: String? = null,
    val rankTitle: String = "Murid",
    val rankLevel: Long = 0L,
    val streakDays: Long = 0L,
    val bestStreak: Long = 0L,
    val xp: Long = 0L,
    val verifiedAge: Boolean = false,
    val mutedPrivate: Boolean = false,
    val mutedUntilMs: Long = 0L,
    val role: String = "user",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val isAdminRole: Boolean
        get() = role.equals("admin", ignoreCase = true)

    val isCurrentlyMuted: Boolean
        get() = mutedUntilMs > System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class PublicChatMessage(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorAvatar: String? = null,
    val authorRank: String = "Murid",
    val text: String = "",
    val replyToId: String? = null,
    val replyToAuthor: String? = null,
    val replyToPreview: String? = null,
    val animeSlug: String? = null,
    val animeTitle: String? = null,
    val animePoster: String? = null,
    val animeSource: String? = null,
    val animeEpisode: String? = null,
    val reactions: Map<String, Long> = emptyMap(),
    val hidden: Boolean = false,
    val reportCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val followingUid: String = "",
    val followerName: String = "",
    val followingName: String = "",
    val followerPhoto: String? = null,
    val followingPhoto: String? = null,
    val createdAt: Timestamp? = null
)

data class FollowState(
    val following: Boolean = false,
    val followedBy: Boolean = false
) {
    val isMutual: Boolean get() = following && followedBy
}

@Keep
@IgnoreExtraProperties
data class DmThread(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderUid: String? = null,
    val mutedBy: List<String> = emptyList(),
    val typingUids: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun partnerUid(myUid: String): String =
        memberUids.firstOrNull { it != myUid }.orEmpty()

    fun partnerName(myUid: String): String =
        memberNames[partnerUid(myUid)] ?: "Teman Arsip"
}

@Keep
@IgnoreExtraProperties
data class DmMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val readBy: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channel: String = "system",
    val title: String = "",
    val body: String = "",
    val deepLink: String? = null,
    val read: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChangelogEntry(
    @DocumentId val id: String = "",
    val versionName: String = "",
    val versionCode: Long = 0L,
    val title: String = "",
    val notes: String = "",
    val published: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val targetType: String = "chat",
    val targetId: String = "",
    val targetAuthorUid: String? = null,
    val reason: String = "",
    val status: String = "open",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditEntry(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val action: String = "",
    val targetPath: String = "",
    val detail: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SystemConfig(
    @DocumentId val id: String = "global",
    val enabledSources: List<String> = listOf("SAMEHADAKU", "KURONIME", "MIRAINIME", "OTAKUDESU"),
    val publicChatEnabled: Boolean = true,
    val maintenanceMessage: String? = null,
    val updatedAt: Timestamp? = null
)

@Serializable
data class GithubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val sha256DownloadUrl: String?,
    val htmlUrl: String
)

sealed interface UpdateCheckResult {
    data object Idle : UpdateCheckResult
    data object Checking : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val release: GithubReleaseInfo) : UpdateCheckResult
    data class Downloading(val progressPercent: Int) : UpdateCheckResult
    data class ReadyToInstall(val apkPath: String, val versionName: String) : UpdateCheckResult
    data class Error(val message: String, val fallbackUrl: String? = null) : UpdateCheckResult
}

data class SecurityStatus(
    val isRootedWarning: Boolean = false,
    val signatureVerified: Boolean = true,
    val certPinningEnabled: Boolean = true,
    val keystoreEncryptionActive: Boolean = true
)
