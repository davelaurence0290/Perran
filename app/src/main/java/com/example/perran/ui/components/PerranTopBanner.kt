package com.example.perran.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.perran.R
import com.example.perran.ui.theme.PerranTheme
import com.example.perran.ui.theme.TopBannerBackgroundDark
import com.example.perran.ui.theme.TopBannerBackgroundLight
import com.example.perran.ui.theme.TopBannerContentDark
import com.example.perran.ui.theme.TopBannerContentLight

/**
 * Common top banner component for Perran activities and screens.
 * Features a distinct green tint, status bar padding for edge-to-edge support,
 * customizable titles, back navigation, and trailing action slots.
 */
@Composable
fun PerranTopBanner(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    val isDark = isSystemInDarkTheme()
    val bannerBackground = if (isDark) TopBannerBackgroundDark else TopBannerBackgroundLight
    val bannerContentColor = if (isDark) TopBannerContentDark else TopBannerContentLight

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
            )
            .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)),
        color = bannerBackground,
        contentColor = bannerContentColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.banner_back_button_desc),
                                tint = bannerContentColor
                            )
                        }
                    }

                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = bannerContentColor
                        )

                        if (!subtitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = bannerContentColor.copy(alpha = 0.82f)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    trailingContent()
                }
            }
        }
    }
}

@Preview(name = "Main Banner - Light", showBackground = true)
@Composable
private fun PerranTopBannerPreviewLight() {
    PerranTheme(darkTheme = false) {
        PerranTopBanner(
            title = "Perran",
            subtitle = "Pairing Randomizer",
            showBackButton = false
        )
    }
}

@Preview(name = "Child Banner With Back - Dark", showBackground = true)
@Composable
private fun PerranTopBannerPreviewDark() {
    PerranTheme(darkTheme = true) {
        PerranTopBanner(
            title = "Target Mode Setup",
            subtitle = "Configure nodes & exclusions",
            showBackButton = true
        )
    }
}
