package id.ac.ub.stealthproxy.ui.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ac.ub.stealthproxy.R
import id.ac.ub.stealthproxy.data.ConfigStatus
import id.ac.ub.stealthproxy.ui.theme.AmberWarn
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
import kotlin.math.ceil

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
                // Editorial Page Title (Unboxed)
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
                    letterSpacing = (-1.0).sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Single Hero Card with Mascot Watermark (Spotlight Target 1)
                EditorialHeroCard(
                    configStatus = configStatus,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        reminderRect = coords.boundsInRoot()
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Clean Section Header (Outside cards)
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

                // Single Grouped White Container for Config & Auto-Open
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

                Spacer(modifier = Modifier.height(16.dp))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Floating Bottom Action Pill (Spotlight Target 3)
            FloatingOpenBronePill(
                onClick = onOpenBrone,
                modifier = Modifier.onGloballyPositioned { coords ->
                    broneRect = coords.boundsInRoot()
                }
            )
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.brone_mask_head),
                contentDescription = "UB Stealth",
                modifier = Modifier.size(28.dp),
                contentScale = ContentScale.Fit
            )

            Text(
                text = "UB Stealth",
                fontSize = 17.sp,
                lineHeight = 22.sp,
                letterSpacing = (-0.4).sp,
                fontWeight = FontWeight.Bold,
                color = WarmInk
            )

            Surface(
                shape = CircleShape,
                color = Color(0xFFEFE9E3)
            ) {
                Text(
                    text = "v1.3.1",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = WarmMuted
                )
            }
        }

        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.85f)
        ) {
            IconButton(onClick = onReplayTutorial) {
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
    val isExpiringSoon = hasConfig && days in 1..5
    val filledBars = if (!hasConfig || days <= 0) {
        0
    } else {
        ceil((days / 30f) * 5f).toInt().coerceIn(1, 5)
    }

    val accentColor = when {
        !hasConfig -> VibrantOrange
        isExpired -> CrimsonErr
        isExpiringSoon -> AmberWarn
        else -> VibrantOrange
    }

    val statusPillLabel = when {
        !hasConfig -> "Menunggu Config"
        isExpired -> "Kedaluwarsa"
        else -> "Config Aktif"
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
            // Card Top Row: Warm Gray Shield Icon + Charcoal Status Pill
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
                    Text(
                        text = statusPillLabel,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CardWhite
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Main Hero Metric + 5-Bar Minimalist Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = editorialTwoTone(
                            boldPart = "$days",
                            regularPart = "Hari",
                            boldColor = if (isExpired) CrimsonErr else WarmInk,
                            regularColor = Color(0xFF57534E)
                        ),
                        fontSize = 38.sp,
                        lineHeight = 42.sp,
                        letterSpacing = (-1.0).sp
                    )

                    Text(
                        text = when {
                            !hasConfig -> "Belum ada config WireGuard"
                            isExpired -> "Masa aktif habis, perbarui config"
                            else -> "Tersisa sebelum kedaluwarsa"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarmInk,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = if (hasConfig) {
                            "Berakhir ${configStatus.expiryDateFormatted} | brone.conf"
                        } else {
                            "Masa aktif 30 hari | Split-tunnel Brone"
                        },
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = WarmMuted
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // 5 Stepped Minimalist Vertical Bars
                val barHeights = listOf(24.dp, 32.dp, 40.dp, 48.dp, 56.dp)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    barHeights.forEachIndexed { index, barHeight ->
                        val isFilled = index < filledBars
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(50))
                                .background(if (isFilled) accentColor else Color(0xFFEFEAE4))
                        )
                    }
                }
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
    val ratio = if (configStatus.hasConfig) {
        (configStatus.remainingDays.coerceIn(0, 30) / 30f)
    } else {
        0f
    }
    val pct = (ratio * 100f).toInt()
    val ringColor = when {
        !configStatus.hasConfig -> VibrantOrange
        configStatus.remainingDays <= 0 -> CrimsonErr
        configStatus.remainingDays <= 5 -> AmberWarn
        else -> VibrantOrange
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(SoftOrangeTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = VibrantOrange,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Pasang / Update Config",
                style = MaterialTheme.typography.titleSmall,
                color = WarmInk,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Tempel kode WireGuard atau impor .conf",
                style = MaterialTheme.typography.labelMedium,
                color = WarmMuted
            )
        }

        Box(
            modifier = Modifier.size(42.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { ratio },
                modifier = Modifier.fillMaxSize(),
                color = ringColor,
                trackColor = Color(0xFFF3EDE7),
                strokeWidth = 3.5.dp,
                strokeCap = StrokeCap.Round
            )
            Text(
                text = "$pct%",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = WarmInk
            )
        }
    }
}

@Composable
private fun AutoOpenRowItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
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
                .background(Color(0xFFF5F2EE)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = WarmInk,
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
                text = "Lewati dashboard saat sesi berikutnya",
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
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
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
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
