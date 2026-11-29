package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.icons.BableDimensionalIcon
import com.example.ui.icons.BableIconType
import com.example.ui.theme.BableRadii
import com.example.ui.theme.BableThemeTokens
import com.example.ui.theme.bableAmbientAura
import com.example.ui.theme.bableInteractiveLight
import com.example.ui.theme.bableLuminousEdge
import com.example.ui.theme.bableLuminousTopHairline
import com.example.ui.theme.bableNotificationPulse

enum class BableTab(
    val label: String,
    val icon: BableIconType,
    val testTag: String,
) {
    HOME("Home", BableIconType.HOME, "nav_home"),
    DISCOVER("Discover", BableIconType.DISCOVER, "nav_discover"),
    CREATE("Create", BableIconType.CREATE, "nav_create"),
    MESSAGES("Messages", BableIconType.MESSAGES, "nav_messages"),
    MY_BEING("My Being", BableIconType.MY_BEING, "nav_my_being"),
}

@Composable
fun BableBottomNavigationBar(
    selectedTab: BableTab,
    unreadMessagesCount: Int,
    onSelectTab: (BableTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(tokens.surface.copy(alpha = 0.96f))
            .bableLuminousTopHairline()
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = tokens.borderSubtle.copy(alpha = 0.4f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BableTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val isCreate = tab == BableTab.CREATE
                val hasUnreadMsg = tab == BableTab.MESSAGES && unreadMessagesCount > 0

                val tabGlowColor = when (tab) {
                    BableTab.DISCOVER -> glow.discoverGlow
                    BableTab.CREATE -> glow.createGlow
                    BableTab.MESSAGES -> if (hasUnreadMsg && !isSelected) glow.notificationGlow else glow.selectedGlow
                    BableTab.MY_BEING -> glow.ambientPrimary
                    BableTab.HOME -> glow.selectedGlow
                }

                val pillWidth by animateDpAsState(
                    targetValue = if (isSelected) 52.dp else 36.dp,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "pill_w_${tab.name}",
                )
                val pillBg by animateColorAsState(
                    targetValue = when {
                        isCreate -> tokens.primary
                        isSelected -> tokens.primarySoft
                        else -> tokens.surface.copy(alpha = 0f)
                    },
                    label = "pill_bg_${tab.name}",
                )

                val iconLift by animateDpAsState(
                    targetValue = if (isSelected && !isCreate) (-2).dp else 0.dp,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                    label = "lift_${tab.name}",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .testTag(tab.testTag)
                        .bableInteractiveLight(
                            glowColor = tabGlowColor,
                            pressedScale = 0.92f,
                            restingGlowAlpha = when {
                                isCreate -> if (tokens.isDark) 0.24f else 0.16f
                                isSelected -> if (tokens.isDark) 0.18f else 0.12f
                                else -> 0f
                            },
                            spread = if (isCreate) 14.dp else 10.dp,
                        )
                        .clip(RoundedCornerShape(BableRadii.md))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelectTab(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer { translationY = iconLift.toPx() }
                            .bableNotificationPulse(
                                active = hasUnreadMsg && !isSelected,
                                color = glow.notificationGlow,
                                spread = 7.dp,
                            )
                            .width(if (isCreate) 46.dp else pillWidth)
                            .height(if (isCreate) 36.dp else 32.dp)
                            .clip(RoundedCornerShape(if (isCreate) 14.dp else BableRadii.pill))
                            .background(pillBg)
                            .then(
                                if (isSelected || isCreate) {
                                    Modifier.bableLuminousEdge(
                                        cornerRadius = if (isCreate) 14.dp else BableRadii.pill,
                                        active = true,
                                        accentColor = if (isCreate) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f) else tabGlowColor,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        BableDimensionalIcon(
                            type = tab.icon,
                            size = if (isCreate) 22.dp else 23.dp,
                            selected = isSelected || isCreate,
                            accentColor = if (tab == BableTab.DISCOVER && isSelected) tokens.primary else tokens.primary,
                            luminousHint = hasUnreadMsg,
                            glowMultiplier = if (isCreate) 1.2f else 1.0f,
                            contentDescription = tab.label,
                        )
                        if (hasUnreadMsg) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 6.dp)
                                    .bableAmbientAura(
                                        active = true,
                                        color = tokens.accentRose,
                                        spread = 5.dp,
                                        alphaMultiplier = 1.1f,
                                    )
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(tokens.accentRose)
                                    .border(1.5.dp, tokens.surface, CircleShape),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (isSelected) tokens.primary else tokens.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun BableNavigationRail(
    selectedTab: BableTab,
    unreadMessagesCount: Int,
    onSelectTab: (BableTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = BableThemeTokens.colors
    val glow = BableThemeTokens.glow
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(84.dp)
            .background(tokens.surface)
            .border(width = 0.8.dp, color = tokens.borderSubtle)
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BableTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val isCreate = tab == BableTab.CREATE
            val hasUnreadMsg = tab == BableTab.MESSAGES && unreadMessagesCount > 0
            val tabGlowColor = when (tab) {
                BableTab.DISCOVER -> glow.discoverGlow
                BableTab.CREATE -> glow.createGlow
                BableTab.MESSAGES -> if (hasUnreadMsg && !isSelected) glow.notificationGlow else glow.selectedGlow
                else -> glow.selectedGlow
            }
            Column(
                modifier = Modifier
                    .testTag(tab.testTag)
                    .bableInteractiveLight(
                        glowColor = tabGlowColor,
                        pressedScale = 0.93f,
                        restingGlowAlpha = if (isSelected || isCreate) 0.16f else 0f,
                    )
                    .clip(RoundedCornerShape(BableRadii.md))
                    .clickable { onSelectTab(tab) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            when {
                                isCreate -> tokens.primary
                                isSelected -> tokens.primarySoft
                                else -> tokens.surface
                            },
                        )
                        .then(
                            if (isSelected || isCreate) {
                                Modifier.bableLuminousEdge(
                                    cornerRadius = 16.dp,
                                    active = true,
                                    accentColor = tabGlowColor,
                                )
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    BableDimensionalIcon(
                        type = tab.icon,
                        size = 24.dp,
                        selected = isSelected || isCreate,
                        luminousHint = hasUnreadMsg,
                        contentDescription = tab.label,
                    )
                    if (hasUnreadMsg) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(tokens.accentRose),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) tokens.primary else tokens.textSecondary,
                )
            }
        }
    }
}
