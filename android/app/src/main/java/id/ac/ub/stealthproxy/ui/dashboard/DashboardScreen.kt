package id.ac.ub.stealthproxy.ui.dashboard

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import id.ac.ub.stealthproxy.R
import id.ac.ub.stealthproxy.data.ConfigStatus
import id.ac.ub.stealthproxy.ui.theme.AmberBg
import id.ac.ub.stealthproxy.ui.theme.AmberWarn
import id.ac.ub.stealthproxy.ui.theme.CardBorder
import id.ac.ub.stealthproxy.ui.theme.CardWhite
import id.ac.ub.stealthproxy.ui.theme.CharcoalDark
import id.ac.ub.stealthproxy.ui.theme.CrimsonBg
import id.ac.ub.stealthproxy.ui.theme.CrimsonErr
import id.ac.ub.stealthproxy.ui.theme.DeepOrange
import id.ac.ub.stealthproxy.ui.theme.EmeraldBg
import id.ac.ub.stealthproxy.ui.theme.EmeraldOk
import id.ac.ub.stealthproxy.ui.theme.SoftOrangeTint
import id.ac.ub.stealthproxy.ui.theme.VibrantOrange
import id.ac.ub.stealthproxy.ui.theme.WarmInk
import id.ac.ub.stealthproxy.ui.theme.WarmMuted
import id.ac.ub.stealthproxy.ui.theme.warmPeachBackground
import id.ac.ub.stealthproxy.ui.tutorial.FreshInstallTutorialDialog
import id.ac.ub.stealthproxy.ui.tutorial.SpotlightOverlay

@Composable
fun DashboardScreen(
    configStatus: ConfigStatus,
    autoOpenBrone: Boolean,
    showFreshInstallTutorialPrompt: Boolean,
    onDismissTutorialPrompt: () -> Unit,
    onAcceptTutorialPrompt: () -> Unit,
    onAutoOpenBroneChange: (Boolean) -> Unit,
    onOpenConfigSheet: () -> Unit,
    onOpenBrone: () -> Unit
) {
    var spotlightStep by rememberSaveable { mutableIntStateOf(0) }
    var reminderRect by remember { mutableStateOf<Rect?>(null) }
    var configRect by remember { mutableStateOf<Rect?>(null) }
    var broneRect by remember { mutableStateOf<Rect?>(null) }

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
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            DashboardHeader(
                onReplayTutorial = { spotlightStep = 1 }
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ExpiryReminderCard(
                    configStatus = configStatus,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        reminderRect = coords.boundsInRoot()
                    }
                )

                ConfigActionCard(
                    hasConfig = configStatus.hasConfig,
                    onClick = onOpenConfigSheet,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        configRect = coords.boundsInRoot()
                    }
                )

                AutoOpenBroneCard(
                    checked = autoOpenBrone,
                    onCheckedChange = onAutoOpenBroneChange
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            OpenBroneButton(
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
private fun DashboardHeader(
    onReplayTutorial: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.brone_mask_head),
                contentDescription = "Maskot Brone",
                modifier = Modifier.size(40.dp),
                contentScale = ContentScale.Fit
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "UB Stealth Browser",
                style = MaterialTheme.typography.titleMedium,
                color = WarmInk,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Brone Only",
                style = MaterialTheme.typography.labelMedium,
                color = DeepOrange
            )
        }

        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, CardBorder)
        ) {
            IconButton(
                onClick = onReplayTutorial,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                    contentDescription = "Tutorial",
                    tint = WarmInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ExpiryReminderCard(
    configStatus: ConfigStatus,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!configStatus.hasConfig) {
                Surface(
                    shape = CircleShape,
                    color = SoftOrangeTint
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(VibrantOrange)
                        )
                        Text(
                            text = "Menunggu Config",
                            style = MaterialTheme.typography.labelMedium,
                            color = DeepOrange
                        )
                    }
                }

                Text(
                    text = "Belum ada konfigurasi",
                    style = MaterialTheme.typography.headlineSmall,
                    color = WarmInk,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Pasang kode WireGuard dari vpn.ub.ac.id atau import file .conf agar Brone bisa diakses lewat jalur kampus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmMuted
                )

                LinearProgressIndicator(
                    progress = { 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = VibrantOrange,
                    trackColor = SoftOrangeTint,
                    strokeCap = StrokeCap.Round
                )
            } else {
                val isExpired = configStatus.remainingDays <= 0
                val isExpiringSoon = configStatus.remainingDays in 1..5
                val progress = (configStatus.remainingDays.coerceIn(0, 30)) / 30f

                val pillBg = if (isExpired) CrimsonBg else EmeraldBg
                val pillFg = if (isExpired) CrimsonErr else EmeraldOk
                val progressColor = when {
                    isExpired -> CrimsonErr
                    isExpiringSoon -> AmberWarn
                    else -> VibrantOrange
                }
                val trackColor = when {
                    isExpired -> CrimsonBg
                    isExpiringSoon -> AmberBg
                    else -> SoftOrangeTint
                }

                Surface(
                    shape = CircleShape,
                    color = pillBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(pillFg)
                        )
                        Text(
                            text = "Tunnel Siap · brone.conf",
                            style = MaterialTheme.typography.labelMedium,
                            color = pillFg
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isExpired) {
                            "Kedaluwarsa"
                        } else {
                            "Sisa ${configStatus.remainingDays} Hari"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = when {
                            isExpired -> CrimsonErr
                            isExpiringSoon -> AmberWarn
                            else -> WarmInk
                        },
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Berakhir ${configStatus.expiryDateFormatted}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmMuted
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = progressColor,
                    trackColor = trackColor,
                    strokeCap = StrokeCap.Round
                )

                Text(
                    text = if (isExpired || isExpiringSoon) {
                        "Segera perbarui file config WireGuard dari vpn.ub.ac.id agar akses Brone tetap lancar."
                    } else {
                        "Masa aktif konfigurasi WireGuard berlaku 30 hari sejak tanggal terbit."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmMuted
                )
            }
        }
    }
}

@Composable
private fun ConfigActionCard(
    hasConfig: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SoftOrangeTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = DeepOrange,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Pasang / Update Config WireGuard",
                    style = MaterialTheme.typography.titleSmall,
                    color = WarmInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (hasConfig) {
                        "Perbarui config dengan paste teks atau import file .conf"
                    } else {
                        "Tempel teks config atau import file .conf dari perangkat"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmMuted
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = WarmMuted,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun AutoOpenBroneCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(22.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Langsung buka Brone saat app dibuka",
                    style = MaterialTheme.typography.titleSmall,
                    color = WarmInk,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Otomatis menuju brone.ub.ac.id jika config aktif",
                    style = MaterialTheme.typography.bodySmall,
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
                    uncheckedTrackColor = CardBorder,
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
private fun OpenBroneButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = VibrantOrange,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Buka Brone",
                    style = MaterialTheme.typography.titleMedium,
                    color = CardWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "brone.ub.ac.id",
                    style = MaterialTheme.typography.bodySmall,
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
