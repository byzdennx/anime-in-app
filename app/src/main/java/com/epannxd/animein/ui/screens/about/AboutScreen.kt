package com.epannxd.animein.ui.screens.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.GlassTopBar
import com.epannxd.animein.ui.components.RankSeal
import com.epannxd.animein.ui.components.SectionHeader
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.epannxd.animein.domain.model.RankTier
import com.example.BuildConfig
import com.example.R

@Composable
fun AboutScreen(
    onBackClick: () -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    val licenses = listOf(
        "Jetpack Compose & Material 3" to "Apache License 2.0",
        "AndroidX Media3 / ExoPlayer" to "Apache License 2.0",
        "Retrofit & OkHttp" to "Apache License 2.0",
        "Coil Compose" to "Apache License 2.0",
        "Room & DataStore" to "Apache License 2.0",
        "Dagger Hilt & Kotlinx Serialization" to "Apache License 2.0"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopBar(
            title = stringResource(R.string.about_title),
            onBackClick = onBackClick
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RankSeal(tier = RankTier.MASTER_ARSIP, size = 64.dp)
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayMedium,
                            color = tokens.inkPrimary
                        )
                        Text(
                            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.accentPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.about_story),
                            style = MaterialTheme.typography.bodyLarge,
                            color = tokens.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.made_by_epannxd),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.inkPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                SectionHeader(title = stringResource(R.string.about_licenses_title))
            }

            items(licenses) { (lib, license) ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column {
                        Text(
                            text = lib,
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.inkPrimary
                        )
                        Text(
                            text = license,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.inkSecondary
                        )
                    }
                }
            }
        }
    }
}
