package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.example.data.media.BableMediaPersistence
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.MediaSource
import com.example.data.model.RelationshipInfo
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge
import com.example.ui.theme.bableNotificationPulse
import com.example.ui.theme.rememberLuminousTextBrush

/**
 * Minimalist Bable brand mark combining a cute luminous double-sync orb with refined gradient-kissed typography.
 */
@Composable
fun BableBrandMark(
    modifier: Modifier = Modifier,
    showTagline: Boolean = false,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val brandTextBrush = rememberLuminousTextBrush(accent = tokens.primary)
    val haloAlpha = glow.scaledAlpha(if (tokens.isDark) 0.30f else 0.20f, 0.38f)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .drawWithCache {
                    val s = size.minDimension.coerceAtLeast(1f)
                    val haloBrush = Brush.radialGradient(
                        colors = listOf(glow.ambientPrimary.copy(alpha = haloAlpha), Color.Transparent),
                        center = Offset(s * 0.50f, s * 0.52f),
                        radius = s * 0.64f,
                    )
                    val orb1Brush = Brush.radialGradient(
                        colors = listOf(Color.White, tokens.primary, tokens.primaryGlow),
                        center = Offset(s * 0.32f, s * 0.34f),
                        radius = s * 0.42f,
                    )
                    val orb2Brush = Brush.radialGradient(
                        colors = listOf(Color.White, tokens.accentRose, tokens.primary),
                        center = Offset(s * 0.62f, s * 0.38f),
                        radius = s * 0.36f,
                    )
                    onDrawBehind {
                        drawCircle(brush = haloBrush, radius = s * 0.64f, center = Offset(s * 0.50f, s * 0.52f))
                        drawCircle(brush = orb1Brush, radius = s * 0.30f, center = Offset(s * 0.36f, s * 0.50f))
                        drawCircle(brush = orb2Brush, radius = s * 0.24f, center = Offset(s * 0.68f, s * 0.54f))
                    }
                },
        )
        Column {
            Text(
                text = "Bable",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    brush = brandTextBrush,
                ),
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
 * High-performance media renderer supporting bundled drawables (decoded asynchronously off main thread via Coil),
 * Android Photo Picker URIs, and serene ambient typography canvases.
 * Zero idle infinite animations once loaded -> silky 120Hz feed scrolling.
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
    val colorFilter = remember(filterTag) {
        when (filterTag) {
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
    }

    val context = LocalContext.current

    when (media) {
        is MediaSource.Drawable -> {
            val request = remember(media.resId, context) {
                ImageRequest.Builder(context)
                    .data(media.resId)
                    .memoryCacheKey("drawable_${media.resId}")
                    .size(960, 720)
                    .precision(Precision.INEXACT)
                    .allowHardware(true)
                    .crossfade(false)
                    .build()
            }
            Box(modifier = modifier.background(tokens.surfaceSubtle)) {
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        is MediaSource.ContentUri -> {
            val isDataImage = BableMediaPersistence.isDataImageUri(media.uriString)
            val cacheKey = remember(media.uriString) {
                BableMediaPersistence.mediaMemoryCacheKey(media.uriString)
            }
            val initialBytes = remember(cacheKey) {
                if (isDataImage) BableMediaPersistence.peekCachedDataImageBytes(media.uriString) else null
            }
            val decodedBytes by produceState<ByteArray?>(
                initialValue = initialBytes,
                key1 = cacheKey,
            ) {
                if (isDataImage && value == null) {
                    value = BableMediaPersistence.decodeDataImageUriAsync(media.uriString)
                }
            }

            val modelData: Any? = if (isDataImage) decodedBytes else media.uriString
            val wasCachedInMemory = initialBytes != null
            val request = remember(cacheKey, modelData, wasCachedInMemory, context) {
                if (modelData == null) {
                    null
                } else {
                    ImageRequest.Builder(context)
                        .data(modelData)
                        .memoryCacheKey(cacheKey)
                        .size(960, 720)
                        .precision(Precision.INEXACT)
                        .allowHardware(true)
                        .crossfade(if (wasCachedInMemory) 0 else 90)
                        .build()
                }
            }
            Box(modifier = modifier.background(tokens.surfaceSubtle)) {
                if (request != null) {
                    AsyncImage(
                        model = request,
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        is MediaSource.AmbientCanvas -> {
            val brush = remember(tokens.isDark, media.startColorHex, media.endColorHex) {
                val start = if (tokens.isDark) Color(0xFF26233A) else Color(media.startColorHex)
                val end = if (tokens.isDark) Color(0xFF332949) else Color(media.endColorHex)
                Brush.linearGradient(listOf(start, end))
            }
            Box(
                modifier = modifier
                    .background(brush)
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
            .bableAmbientAura(
                active = showLinked,
                color = tokens.accentRose,
                spread = 10.dp,
                alphaMultiplier = 0.55f,
            )
            .clip(RoundedCornerShape(BableRadii.pill))
            .background(tokens.primarySoft.copy(alpha = 0.72f))
            .bableLuminousEdge(
                cornerRadius = BableRadii.pill,
                active = showLinked,
                accentColor = if (showLinked) tokens.accentRose else tokens.primary,
            )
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
    destructive: Boolean = false,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    val bg = when {
        !enabled -> tokens.surfaceSubtle
        destructive -> tokens.accentRoseSoft
        filled -> tokens.primary
        else -> tokens.surfaceElevated
    }
    val content = when {
        !enabled -> tokens.textTertiary
        destructive -> tokens.accentRose
        filled -> tokens.onPrimary
        else -> tokens.textPrimary
    }
    // Primary filled buttons get a restrained, distinctive glow; secondary stays clean; destructive never glows
    val restingGlow = if (filled && enabled && !destructive) {
        if (tokens.isDark) 0.22f else 0.15f
    } else {
        0f
    }
    val touchGlowColor = if (destructive) Color.Transparent else glow.interactiveGlow

    Box(
        modifier = modifier
            .bableInteractiveLight(
                glowColor = touchGlowColor,
                pressedScale = 0.96f,
                enabled = enabled,
                restingGlowAlpha = restingGlow,
                spread = 14.dp,
            )
            .clip(RoundedCornerShape(BableRadii.pill))
            .background(
                if (filled && enabled && !destructive) {
                    Brush.verticalGradient(
                        colors = listOf(
                            tokens.primary,
                            tokens.primary.copy(alpha = 0.92f),
                        ),
                    )
                } else {
                    Brush.verticalGradient(listOf(bg, bg))
                },
            )
            .then(
                when {
                    destructive -> Modifier.border(1.dp, tokens.accentRose.copy(alpha = 0.35f), RoundedCornerShape(BableRadii.pill))
                    filled && enabled -> Modifier.bableLuminousEdge(
                        cornerRadius = BableRadii.pill,
                        active = true,
                        accentColor = Color.White.copy(alpha = if (tokens.isDark) 0.45f else 0.72f),
                    )
                    !filled -> Modifier.border(1.dp, tokens.border, RoundedCornerShape(BableRadii.pill))
                    else -> Modifier
                },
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
    val glow = BableThemeTokens.glow
    val hasAlert = badgeCount > 0

    Box(
        modifier = modifier
            .bableInteractiveLight(
                glowColor = if (hasAlert) glow.notificationGlow else glow.interactiveGlow,
                pressedScale = 0.91f,
                restingGlowAlpha = if (selected) 0.16f else 0f,
                spread = 10.dp,
            )
            .bableNotificationPulse(
                active = hasAlert,
                color = glow.notificationGlow,
                spread = 6.dp,
            )
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tokens.surfaceElevated)
                .bableLuminousEdge(
                    cornerRadius = 19.dp,
                    active = selected || hasAlert,
                    accentColor = if (hasAlert) glow.notificationGlow else glow.luminousEdge,
                ),
            contentAlignment = Alignment.Center,
        ) {
            BableDimensionalIcon(
                type = icon,
                size = 20.dp,
                selected = selected,
                luminousHint = hasAlert,
                contentDescription = contentDescription,
            )
        }
        if (hasAlert) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .bableAmbientAura(
                        active = true,
                        color = tokens.accentRose,
                        spread = 6.dp,
                        alphaMultiplier = 1.15f,
                    )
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
    val glow = BableThemeTokens.glow
    val glowAlpha = glow.scaledAlpha(glow.selectedAlpha * 0.55f, maxAlpha = 0.28f)
    Box(
        modifier = modifier
            .drawWithCache {
                val radius = size.minDimension * 0.56f + 5.dp.toPx()
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val brush = Brush.radialGradient(
                    colors = listOf(tokens.primary.copy(alpha = glowAlpha), Color.Transparent),
                    center = center,
                    radius = radius.coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawCircle(brush = brush, radius = radius, center = center)
                }
            }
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

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun formatCompactCount(count: Int): String = when {
    count >= 10_000 -> "${count / 1000}k"
    count >= 1_000 -> String.format("%.1fk", count / 1000f)
    else -> count.toString()
}
