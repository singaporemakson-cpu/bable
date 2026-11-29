package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.network.ConnectivityBannerState
import com.example.ui.motion.rememberReducedMotion
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens

/**
 * Subtle cosmic-lit shimmer brush calibrated for Bable's warm light and velvety dark themes.
 * Automatically degrades to a calm static tone when reduced motion is enabled.
 */
@Composable
fun rememberBableShimmerBrush(): Brush {
    val tokens = BableThemeTokens.colors
    val reducedMotion = rememberReducedMotion()
    val base = if (tokens.isDark) Color(0xFF232234) else Color(0xFFECE9F5)
    val midGlow = if (tokens.isDark) Color(0xFF343150) else Color(0xFFF6F2FF)
    val peak = if (tokens.isDark) Color(0xFF3F3A60) else Color(0xFFFAF8FF)

    if (reducedMotion) {
        return Brush.linearGradient(listOf(base, midGlow))
    }

    val transition = rememberInfiniteTransition(label = "bable_shimmer")
    val shift by transition.animateFloat(
        initialValue = -320f,
        targetValue = 980f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_x",
    )

    return Brush.linearGradient(
        colors = listOf(base, midGlow, peak, midGlow, base),
        start = Offset(shift, 0f),
        end = Offset(shift + 380f, 180f),
    )
}

@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(BableRadii.sm),
) {
    val brush = rememberBableShimmerBrush()
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush),
    )
}

@Composable
fun SkeletonAvatar(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    SkeletonBlock(
        modifier = modifier.size(size),
        shape = CircleShape,
    )
}

@Composable
fun PulsesStripSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(5) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SkeletonAvatar(size = 60.dp)
                Spacer(Modifier.height(7.dp))
                SkeletonBlock(modifier = Modifier.width(46.dp).height(10.dp), shape = CircleShape)
            }
        }
    }
}

@Composable
fun FeedPostSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SkeletonAvatar(size = 40.dp)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBlock(modifier = Modifier.width(120.dp).height(12.dp), shape = CircleShape)
                SkeletonBlock(modifier = Modifier.width(84.dp).height(9.dp), shape = CircleShape)
            }
        }
        SkeletonBlock(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f),
            shape = RoundedCornerShape(BableRadii.lg),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(modifier = Modifier.width(56.dp).height(24.dp), shape = CircleShape)
            SkeletonBlock(modifier = Modifier.width(48.dp).height(24.dp), shape = CircleShape)
            Spacer(Modifier.weight(1f))
            SkeletonBlock(modifier = Modifier.size(24.dp), shape = CircleShape)
        }
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.86f).height(12.dp), shape = CircleShape)
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.55f).height(11.dp), shape = CircleShape)
    }
}

@Composable
fun ProfileDetailsSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.74f).height(12.dp), shape = CircleShape)
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.52f).height(12.dp), shape = CircleShape)
        SkeletonBlock(modifier = Modifier.width(150.dp).height(28.dp), shape = RoundedCornerShape(BableRadii.pill))
        SkeletonBlock(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(BableRadii.lg),
        )
    }
}

@Composable
fun ProfileGridSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SkeletonBlock(
                    modifier = Modifier.weight(1f).aspectRatio(1f),
                    shape = RoundedCornerShape(BableRadii.md),
                )
                SkeletonBlock(
                    modifier = Modifier.weight(1f).aspectRatio(1f),
                    shape = RoundedCornerShape(BableRadii.md),
                )
            }
        }
    }
}

@Composable
fun DiscoverGridSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                SkeletonBlock(
                    modifier = Modifier.width(148.dp).height(168.dp),
                    shape = RoundedCornerShape(BableRadii.lg),
                )
            }
        }
        SkeletonBlock(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f),
            shape = RoundedCornerShape(BableRadii.lg),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SkeletonBlock(
                modifier = Modifier.weight(1f).aspectRatio(0.88f),
                shape = RoundedCornerShape(BableRadii.lg),
            )
            SkeletonBlock(
                modifier = Modifier.weight(1f).aspectRatio(0.88f),
                shape = RoundedCornerShape(BableRadii.lg),
            )
        }
    }
}

@Composable
fun CommentsListSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(3) { idx ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                SkeletonAvatar(size = 34.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SkeletonBlock(modifier = Modifier.width((92 + idx * 18).dp).height(11.dp), shape = CircleShape)
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.88f - idx * 0.1f).height(12.dp), shape = CircleShape)
                }
            }
        }
    }
}

@Composable
fun ConversationListSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(4) { idx ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SkeletonAvatar(size = 52.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    SkeletonBlock(modifier = Modifier.width((110 + idx * 14).dp).height(13.dp), shape = CircleShape)
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.76f).height(11.dp), shape = CircleShape)
                }
            }
        }
    }
}

@Composable
fun ChatMessagesSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SkeletonBlock(modifier = Modifier.width(210.dp).height(46.dp), shape = RoundedCornerShape(18.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SkeletonBlock(modifier = Modifier.width(185.dp).height(42.dp), shape = RoundedCornerShape(18.dp))
        }
        SkeletonBlock(modifier = Modifier.width(235.dp).height(54.dp), shape = RoundedCornerShape(18.dp))
    }
}

@Composable
fun NotificationsListSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(5) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SkeletonAvatar(size = 44.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.84f).height(12.dp), shape = CircleShape)
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.45f).height(10.dp), shape = CircleShape)
                }
            }
        }
    }
}

@Composable
fun NetworkErrorRetryCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(BableRadii.lg))
            .background(tokens.surface)
            .border(1.dp, tokens.border, RoundedCornerShape(BableRadii.lg))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
        )
        BablePillButton(
            text = "Retry Sync",
            filled = true,
            onClick = onRetry,
        )
    }
}

@Composable
fun ConnectivityStatusPill(
    state: ConnectivityBannerState,
    modifier: Modifier = Modifier,
) {
    if (state == ConnectivityBannerState.ONLINE) return
    val tokens = BableThemeTokens.colors
    val bg = if (state == ConnectivityBannerState.OFFLINE) tokens.accentRoseSoft else tokens.primarySoft
    val fg = if (state == ConnectivityBannerState.OFFLINE) tokens.accentRose else tokens.primary
    val label = if (state == ConnectivityBannerState.OFFLINE) "Offline · Cached view" else "Slow connection · Syncing progressively"

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(BableRadii.pill))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.25f), RoundedCornerShape(BableRadii.pill))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(fg),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
        )
    }
}
