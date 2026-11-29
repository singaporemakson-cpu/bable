package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.MediaSource
import com.example.data.model.RelationshipInfo
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.motion.bablePressScale
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens

/**
 * Minimalist Bable brand mark combining a cute dimensional double-sync orb with refined typography.
 */
@Composable
fun BableBrandMark(
    modifier: Modifier = Modifier,
    showTagline: Boolean = false,
) {
    val tokens = BableThemeTokens.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(modifier = Modifier.size(26.dp)) {
            val s = size.minDimension
            // Twin dimensional synced orbs
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, tokens.primary, tokens.primaryGlow),
                    center = Offset(s * 0.32f, s * 0.34f),
                    radius = s * 0.42f,
                ),
                radius = s * 0.30f,
                center = Offset(s * 0.36f, s * 0.50f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, tokens.accentRose, tokens.primary),
                    center = Offset(s * 0.62f, s * 0.38f),
                    radius = s * 0.36f,
                ),
                radius = s * 0.24f,
                center = Offset(s * 0.68f, s * 0.54f),
            )
        }
        Column {
            Text(
                text = "Bable",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = tokens.textPrimary,
            )
            if (showTagline) {
                Text(
                    text = "Sync your life",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                )
            }
        }
    }
}

/**
 * Unified high-resolution media renderer supporting bundled drawables, Android Photo Picker URIs,
 * and serene ambient typography canvases with optional gentle tone filters.
 */
@Composable
fun BableMediaView(
    media: MediaSource,
    contentDescription: String,
    modifier: Modifier = Modifier,
    filterTag: String = "Natural",
    textTitle: String? = null,
) {
    val tokens = BableThemeTokens.colors
    val colorFilter = when (filterTag) {
        "Mono" -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        "Soft Pearl" -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    1.04f, 0f, 0f, 0f, 6f,
                    0f, 1.02f, 0f, 0f, 4f,
                    0f, 0f, 1.08f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
        "Warm Dusk" -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    1.08f, 0f, 0f, 0f, 8f,
                    0f, 1.00f, 0f, 0f, 2f,
                    0f, 0f, 0.94f, 0f, 4f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
        else -> null
    }

    val context = LocalContext.current
    val shimmerBrush = rememberBableShimmerBrush()

    when (media) {
        is MediaSource.Drawable -> {
            Box(modifier = modifier.background(shimmerBrush)) {
                Image(
                    painter = painterResource(id = media.resId),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        is MediaSource.ContentUri -> {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(media.uriString)
                    .crossfade(220)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                loading = {
                    Box(modifier = Modifier.fillMaxSize().background(shimmerBrush))
                },
                modifier = modifier,
            )
        }
        is MediaSource.AmbientCanvas -> {
            val start = if (tokens.isDark) {
                Color(0xFF26233A)
            } else {
                Color(media.startColorHex)
            }
            val end = if (tokens.isDark) {
                Color(0xFF332949)
            } else {
                Color(media.endColorHex)
            }
            Box(
                modifier = modifier
                    .background(Brush.linearGradient(listOf(start, end)))
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (!textTitle.isNullOrBlank()) {
                        Text(
                            text = textTitle.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.primary,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        text = media.accentText,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun RelationshipPill(
    relationship: RelationshipInfo,
    isOwner: Boolean,
    modifier: Modifier = Modifier,
    onLinkedUserClick: ((String) -> Unit)? = null,
) {
    val tokens = BableThemeTokens.colors
    if (!relationship.isPublic && !isOwner) return

    val linkedId = relationship.linkedUserId
    val showLinked = relationship.isMutuallyConfirmed && !relationship.linkedUsername.isNullOrBlank()

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(BableRadii.pill))
            .background(tokens.primarySoft.copy(alpha = 0.72f))
            .border(1.dp, tokens.borderSubtle, RoundedCornerShape(BableRadii.pill))
            .then(
                if (showLinked && linkedId != null && onLinkedUserClick != null) {
                    Modifier.clickable { onLinkedUserClick(linkedId) }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BableDimensionalIcon(
            type = BableIconType.LINK_HEART,
            size = 15.dp,
            selected = true,
            accentColor = if (showLinked) tokens.accentRose else tokens.primary,
        )
        Text(
            text = buildString {
                append(relationship.displayLabel)
                if (showLinked) {
                    append(" · @")
                    append(relationship.linkedUsername)
                } else if (!relationship.linkedUsername.isNullOrBlank() && isOwner) {
                    append(" · Pending @")
                    append(relationship.linkedUsername)
                }
                if (!relationship.isPublic && isOwner) {
                    append(" (Private)")
                }
            },
            style = MaterialTheme.typography.labelMedium,
            color = tokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BablePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
) {
    val tokens = BableThemeTokens.colors
    val bg = when {
        !enabled -> tokens.surfaceSubtle
        filled -> tokens.primary
        else -> tokens.surfaceElevated
    }
    val content = when {
        !enabled -> tokens.textTertiary
        filled -> tokens.onPrimary
        else -> tokens.textPrimary
    }
    Box(
        modifier = modifier
            .bablePressScale(pressedScale = 0.96f, enabled = enabled)
            .clip(RoundedCornerShape(BableRadii.pill))
            .background(bg)
            .then(
                if (!filled) Modifier.border(1.dp, tokens.border, RoundedCornerShape(BableRadii.pill)) else Modifier,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
fun BableIconCircleButton(
    icon: BableIconType,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    badgeCount: Int = 0,
) {
    val tokens = BableThemeTokens.colors
    Box(
        modifier = modifier
            .bablePressScale(pressedScale = 0.91f)
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tokens.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            BableDimensionalIcon(
                type = icon,
                size = 20.dp,
                selected = selected,
                contentDescription = contentDescription,
            )
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(tokens.accentRose)
                    .border(1.5.dp, tokens.background, CircleShape),
            )
        }
    }
}

@Composable
fun VerifiedBeingDot(modifier: Modifier = Modifier) {
    val tokens = BableThemeTokens.colors
    Box(
        modifier = modifier
            .size(15.dp)
            .clip(CircleShape)
            .background(tokens.primarySoft),
        contentAlignment = Alignment.Center,
    ) {
        BableDimensionalIcon(
            type = BableIconType.SPARKLE,
            size = 10.dp,
            selected = true,
            accentColor = tokens.primary,
        )
    }
}

fun shareTextViaAndroid(context: Context, title: String, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
        type = "text/plain"
    }
    val chooser = Intent.createChooser(sendIntent, title)
    context.startActivity(chooser)
}

fun formatCompactCount(count: Int): String = when {
    count >= 10_000 -> "${count / 1000}k"
    count >= 1_000 -> String.format("%.1fk", count / 1000f)
    else -> count.toString()
}
