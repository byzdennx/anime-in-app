package com.epannxd.animein.ui.components

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.ui.theme.LocalAnimeInTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareAnimeSheet(
    detail: AnimeDetail,
    episodeNumber: String? = null,
    isSignedIn: Boolean,
    onShareToPublicChat: (note: String) -> Unit,
    onMessageCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var note by remember {
        mutableStateOf(
            if (episodeNumber != null) "Lagi nonton ${detail.title} Ep $episodeNumber nih!"
            else "Rekomendasi anime: ${detail.title}"
        )
    }
    val deepLink = if (episodeNumber != null) {
        "animein://watch/${detail.sourceId.name}/${detail.slug}/$episodeNumber"
    } else {
        "animein://anime/${detail.sourceId.name}/${detail.slug}"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.backgroundBase
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Bagikan ${detail.title}",
                style = MaterialTheme.typography.headlineSmall,
                color = tokens.inkPrimary
            )

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 240) note = it },
                label = { Text("Catatan untuk Ruang Publik") },
                modifier = Modifier.fillMaxWidth()
            )

            VintageButton(
                text = if (isSignedIn) "Bagikan ke Ruang Publik" else "Masuk Google untuk Share ke Ruang Publik",
                icon = Icons.Outlined.Forum,
                enabled = isSignedIn && note.isNotBlank(),
                onClick = {
                    onShareToPublicChat(note)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_to_public_chat_button")
            )

            VintageButton(
                text = "Salin tautan animein://",
                icon = Icons.Filled.ContentCopy,
                style = VintageButtonStyle.SECONDARY,
                onClick = {
                    clipboard.setText(AnnotatedString(deepLink))
                    onMessageCopied()
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_copy_link_button")
            )

            VintageButton(
                text = "Bagikan lewat Sistem",
                icon = Icons.Filled.Share,
                style = VintageButtonStyle.SECONDARY,
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, detail.title)
                        putExtra(Intent.EXTRA_TEXT, "$note\n$deepLink")
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Bagikan Anime"))
                    }
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_system_button")
            )

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
