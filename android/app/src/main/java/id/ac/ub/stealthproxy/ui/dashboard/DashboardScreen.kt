package id.ac.ub.stealthproxy.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ac.ub.stealthproxy.data.ConfigStatus
import id.ac.ub.stealthproxy.ui.theme.CardWhite
import id.ac.ub.stealthproxy.ui.theme.CharcoalDark
import id.ac.ub.stealthproxy.ui.theme.CrimsonErr
import id.ac.ub.stealthproxy.ui.theme.SoftOrangeTint
import id.ac.ub.stealthproxy.ui.theme.VibrantOrange
import id.ac.ub.stealthproxy.ui.theme.WarmInk
import id.ac.ub.stealthproxy.ui.theme.WarmMuted
import id.ac.ub.stealthproxy.ui.theme.editorialTwoTone
import id.ac.ub.stealthproxy.ui.theme.warmPeachBackground
import id.ac.ub.stealthproxy.ui.tutorial.FreshInstallTutorialDialog
import id.ac.ub.stealthproxy.ui.tutorial.SpotlightOverlay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    configStatus: ConfigStatus,
    autoOpenBrone: Boolean,
    showFreshInstallTutorialPrompt: Boolean,
    onDismissTutorialPrompt: () -> Unit,
    onAcceptTutorialPrompt: () -> Unit,
    onAutoOpenBroneChange: (Boolean) -> Unit,
    onOpenConfigSheet: () -> Unit,
    onOpenBrone: () -> Unit,
    onOpenVpnPortal: () -> Unit = onOpenConfigSheet
) {
    var spotlightStep by rememberSaveable { mutableIntStateOf(0) }
    var reminderRect by remember { mutableStateOf<Rect?>(null) }
    var configRect by remember { mutableStateOf<Rect?>(null) }
    var broneRect by remember { mutableStateOf<Rect?>(null) }
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { entered = true }

    val heroAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "heroAlpha"
    )
    val heroOffsetDp by animateFloatAsState(
        targetValue = if (entered) 0f else 14f,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "heroOffset"
    )
    val listAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 320, delayMillis = 70, easing = FastOutSlowInEasing),
        label = "listAlpha"
    )
    val listOffsetDp by animateFloatAsState(
        targetValue = if (entered) 0f else 18f,
        animationSpec = tween(durationMillis = 360, delayMillis = 70, easing = FastOutSlowInEasing),
        label = "listOffset"
    )
    val ctaAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 320, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "ctaAlpha"
    )
    val ctaOffsetDp by animateFloatAsState(
        targetValue = if (entered) 0f else 20f,
        animationSpec = tween(durationMillis = 360, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "ctaOffset"
    )

    val todayLabel = remember {
        val raw = SimpleDateFormat("EEEE, d MMM", Locale("id", "ID")).format(Date())
        raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("id", "ID")) else it.toString() }
    }

    val activeTargetRect = when (spotlightStep) {
        1 -> reminderRect
        2 -> configRect
        3 -> broneRect
        else -> null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .warmPeachBackground()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            MinimalDashboardTopBar(
                onReplayTutorial = { spotlightStep = 1 }
            )

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = todayLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = WarmMuted
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = editorialTwoTone("Status", "Koneksi"),
                    fontSize = 36.sp,
                    lineHeight = 42.sp,
                    letterSpacing = (-0.8).sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Single Clean Hero Card (Spotlight Target 1)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            reminderRect = coords.boundsInRoot()
                        }
                ) {
                    EditorialHeroCard(
                        configStatus = configStatus,
                        modifier = Modifier.graphicsLayer {
                            alpha = heroAlpha
                            translationY = heroOffsetDp.dp.toPx()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Clean Section Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = listAlpha
                            translationY = listOffsetDp.dp.toPx()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Konfigurasi & Akses",
                            fontSize = 17.sp,
                            lineHeight = 22.sp,
                            letterSpacing = (-0.3).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarmInk
                        )

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenVpnPortal)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "vpn.ub.ac.id",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = VibrantOrange
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Buka vpn.ub.ac.id",
                                tint = VibrantOrange,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Single Grouped White Container
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = CardWhite,
                        shadowElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ConfigRowItem(
                                configStatus = configStatus,
                                onClick = onOpenConfigSheet,
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    configRect = coords.boundsInRoot()
                                }
                            )

                            HorizontalDivider(
                                thickness = 1.dp,
                                color = Color(0xFFF3ECE6),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            AutoOpenRowItem(
                                checked = autoOpenBrone,
                                onCheckedChange = onAutoOpenBroneChange
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Floating Bottom Action Pill (Spotlight Target 3)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        broneRect = coords.boundsInRoot()
                    }
            ) {
                FloatingOpenBronePill(
                    onClick = onOpenBrone,
                    modifier = Modifier.graphicsLayer {
                        alpha = ctaAlpha
                        translationY = ctaOffsetDp.dp.toPx()
                    }
                )
            }
        }

        if (showFreshInstallTutorialPrompt && spotlightStep == 0) {
            FreshInstallTutorialDialog(
                onDismiss = onDismissTutorialPrompt,
                onStartTutorial = {
                    onAcceptTutorialPrompt()
                    spotlightStep = 1
                }
            )
        }

        if (spotlightStep in 1..3) {
            SpotlightOverlay(
                step = spotlightStep,
                targetRect = activeTargetRect,
                onNext = {
                    spotlightStep = if (spotlightStep < 3) spotlightStep + 1 else 0
                },
                onSkip = {
                    spotlightStep = 0
                }
            )
        }
    }
}

@Composable
private fun MinimalDashboardTopBar(
    onReplayTutorial: () -> Unit
) {
    val helpInteraction = remember { MutableInteractionSource() }
    val isHelpPressed by helpInteraction.collectIsPressedAsState()
    val helpScale by animateFloatAsState(
        targetValue = if (isHelpPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "helpScale"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "UB Stealth",
            fontSize = 18.sp,
            lineHeight = 24.sp,
            letterSpacing = (-0.5).sp,
            fontWeight = FontWeight.Bold,
            color = WarmInk
        )

        Surface(
            onClick = onReplayTutorial,
            interactionSource = helpInteraction,
            modifier = Modifier
                .size(40.dp)
                .graphicsLayer {
                    scaleX = helpScale
                    scaleY = helpScale
                },
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.85f)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                    contentDescription = "Tutorial",
                    tint = WarmInk,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun EditorialHeroCard(
    configStatus: ConfigStatus,
    modifier: Modifier = Modifier
) {
    val hasConfig = configStatus.hasConfig
    val days = if (hasConfig) configStatus.remainingDays.coerceIn(0, 30) else 0
    val isExpired = hasConfig && days <= 0

    var cardEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { cardEntered = true }

    val animatedDays by animateIntAsState(
        targetValue = if (cardEntered) days else 0,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "heroDays"
    )
    val daysColor by animateColorAsState(
        targetValue = if (isExpired) CrimsonErr else WarmInk,
        animationSpec = tween(durationMillis = 240),
        label = "heroDaysColor"
    )

    val statusPillLabel = when {
        !hasConfig -> "Menunggu Config"
        isExpired -> "Kedaluwarsa"
        else -> "Config Aktif"
    }

    val conciseStatusLine = when {
        !hasConfig -> "Belum ada config"
        isExpired -> "Masa aktif berakhir"
        else -> "Aktif hingga ${configStatus.expiryDateFormatted}"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = CardWhite,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF5F2EE)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = WarmInk,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = CharcoalDark
                ) {
                    AnimatedContent(
                        targetState = statusPillLabel,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(200)) togetherWith
                                fadeOut(animationSpec = tween(150))
                        },
                        label = "heroStatusPill"
                    ) { label ->
                        Text(
                            text = label,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CardWhite
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = editorialTwoTone(
                    boldPart = "$animatedDays",
                    regularPart = "Hari",
                    boldColor = daysColor,
                    regularColor = Color(0xFF57534E)
                ),
                fontSize = 38.sp,
                lineHeight = 42.sp,
                letterSpacing = (-0.8).sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            AnimatedContent(
                targetState = conciseStatusLine,
                transitionSpec = {
                    fadeIn(animationSpec = tween(200)) togetherWith
                        fadeOut(animationSpec = tween(150))
                },
                label = "heroStatusLine"
            ) { statusLine ->
                Text(
                    text = statusLine,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = WarmMuted
                )
            }
        }
    }
}

@Composable
private fun ConfigRowItem(
    configStatus: ConfigStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConfigInstalled = configStatus.hasConfig
    val iconBgColor by animateColorAsState(
        targetValue = if (!isConfigInstalled) Color(0xFFFFF7ED) else Color(0xFFF5F5F4),
        animationSpec = tween(durationMillis = 220),
        label = "configIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (!isConfigInstalled) Color(0xFFEA580C) else Color(0xFF57534E),
        animationSpec = tween(durationMillis = 220),
        label = "configIconTint"
    )
    val subtitleColor by animateColorAsState(
        targetValue = if (!isConfigInstalled) Color(0xFFEA580C) else WarmMuted,
        animationSpec = tween(durationMillis = 220),
        label = "configSubtitleColor"
    )
    val chevronTint by animateColorAsState(
        targetValue = if (!isConfigInstalled) Color(0xFFEA580C) else Color(0xFF9CA3AF),
        animationSpec = tween(durationMillis = 220),
        label = "configChevronTint"
    )

    val rowInteraction = remember { MutableInteractionSource() }
    val isPressed by rowInteraction.collectIsPressedAsState()
    val rowScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "configRowScale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .clickable(
                interactionSource = rowInteraction,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(iconBgColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Config",
                style = MaterialTheme.typography.titleSmall,
                color = WarmInk,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (!isConfigInstalled) "Belum terpasang" else "Impor .conf atau tempel teks",
                style = MaterialTheme.typography.labelMedium,
                color = subtitleColor,
                fontWeight = if (!isConfigInstalled) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = chevronTint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun AutoOpenRowItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val iconBgColor by animateColorAsState(
        targetValue = if (checked) SoftOrangeTint else Color(0xFFF5F2EE),
        animationSpec = tween(durationMillis = 220),
        label = "autoOpenIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (checked) VibrantOrange else WarmInk,
        animationSpec = tween(durationMillis = 220),
        label = "autoOpenIconTint"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(iconBgColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Langsung ke Brone",
                style = MaterialTheme.typography.titleSmall,
                color = WarmInk,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Lewati dashboard saat buka",
                style = MaterialTheme.typography.labelMedium,
                color = WarmMuted
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CardWhite,
                checkedTrackColor = VibrantOrange,
                uncheckedThumbColor = CardWhite,
                uncheckedTrackColor = Color(0xFFE5DFD7),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun FloatingOpenBronePill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pillScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bronePillScale"
    )
    val arrowNudgeDp by animateDpAsState(
        targetValue = if (isPressed) 3.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "broneArrowNudge"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .graphicsLayer {
                scaleX = pillScale
                scaleY = pillScale
            },
        shape = CircleShape,
        color = VibrantOrange,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Buka Brone",
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    letterSpacing = (-0.3).sp,
                    fontWeight = FontWeight.Bold,
                    color = CardWhite
                )
                Text(
                    text = "brone.ub.ac.id",
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = CardWhite.copy(alpha = 0.88f)
                )
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(CharcoalDark),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Buka Brone",
                    tint = CardWhite,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            translationX = arrowNudgeDp.toPx()
                        }
                )
            }
        }
    }
}
