package id.ac.ub.stealthproxy.ui.tutorial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import id.ac.ub.stealthproxy.R
import id.ac.ub.stealthproxy.ui.theme.CardBorder
import id.ac.ub.stealthproxy.ui.theme.CardWhite
import id.ac.ub.stealthproxy.ui.theme.CharcoalDark
import id.ac.ub.stealthproxy.ui.theme.VibrantOrange
import id.ac.ub.stealthproxy.ui.theme.WarmInk
import id.ac.ub.stealthproxy.ui.theme.WarmMuted
import id.ac.ub.stealthproxy.ui.theme.WarmPeachTop
import kotlin.math.roundToInt

@Composable
fun FreshInstallTutorialDialog(
    onDismiss: () -> Unit,
    onStartTutorial: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = CardWhite,
            border = BorderStroke(1.dp, CardBorder),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(WarmPeachTop),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.brone_mask_head),
                        contentDescription = "Maskot Brone",
                        modifier = Modifier.size(54.dp),
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Apakah kamu mau mengikuti tutorial singkat?",
                    style = MaterialTheme.typography.titleLarge,
                    color = WarmInk,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Kami akan menunjukkan 3 bagian utama di dashboard agar kamu bisa langsung pasang config dan buka Brone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = WarmMuted
                        )
                    ) {
                        Text(
                            text = "Lewati",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = onStartTutorial,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VibrantOrange,
                            contentColor = CardWhite
                        )
                    ) {
                        Text(
                            text = "Ya, Mulai",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private data class SpotlightStepCopy(
    val title: String,
    val description: String
)

private fun spotlightCopyFor(step: Int): SpotlightStepCopy = when (step) {
    1 -> SpotlightStepCopy(
        title = "Reminder Masa Aktif Config",
        description = "Cek sisa masa aktif konfigurasi WireGuard (30 hari) di sini supaya kamu tahu kapan harus memperbarui."
    )
    2 -> SpotlightStepCopy(
        title = "Pasang / Update Config",
        description = "Tempel (paste) kode config dari vpn.ub.ac.id atau import file .conf di sini."
    )
    else -> SpotlightStepCopy(
        title = "Buka Brone Langsung",
        description = "Setelah config terpasang, ketuk tombol ini untuk langsung membuka brone.ub.ac.id lewat jalur kampus."
    )
}

@Composable
fun SpotlightOverlay(
    step: Int, // 1..3
    targetRect: Rect?,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    if (step !in 1..3) return

    val copy = spotlightCopyFor(step)
    val density = LocalDensity.current
    var containerHeightPx by remember { mutableIntStateOf(0) }
    var calloutHeightPx by remember { mutableIntStateOf(0) }

    val statusBarTopPx = WindowInsets.statusBars.getTop(density)
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density)
    val inflatePx = with(density) { 6.dp.toPx() }
    val gapPx = with(density) { 16.dp.toPx() }
    val safeMarginPx = with(density) { 16.dp.toPx() }

    val hasValidRect = targetRect != null && !targetRect.isEmpty && containerHeightPx > 0
    val offsetY = if (hasValidRect && targetRect != null) {
        val showAbove = targetRect.bottom > (containerHeightPx * 0.5f)
        val minTopPx = statusBarTopPx + safeMarginPx
        val maxTopPx = (containerHeightPx - navBarBottomPx - safeMarginPx - calloutHeightPx)
            .coerceAtLeast(minTopPx)
        val rawTop = if (showAbove) {
            targetRect.top - inflatePx - gapPx - calloutHeightPx
        } else {
            targetRect.bottom + inflatePx + gapPx
        }
        rawTop.coerceIn(minTopPx, maxTopPx).roundToInt()
    } else {
        0
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height }
            .pointerInput(Unit) {
                detectTapGestures { /* Consume all background clicks while spotlight is active */ }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.72f))

            if (targetRect != null && !targetRect.isEmpty) {
                val inflated = targetRect.inflate(inflatePx)
                val cornerPx = 24.dp.toPx()

                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(inflated.left, inflated.top),
                    size = Size(inflated.width, inflated.height),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    blendMode = BlendMode.Clear
                )

                drawRoundRect(
                    color = VibrantOrange,
                    topLeft = Offset(inflated.left, inflated.top),
                    size = Size(inflated.width, inflated.height),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        val calloutModifier = if (hasValidRect) {
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, offsetY) }
                .padding(horizontal = 20.dp)
                .alpha(if (calloutHeightPx > 0) 1f else 0f)
        } else {
            Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(horizontal = 20.dp)
        }

        Surface(
            modifier = calloutModifier.onSizeChanged { calloutHeightPx = it.height },
            shape = RoundedCornerShape(22.dp),
            color = CharcoalDark,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = VibrantOrange.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "$step/3",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = VibrantOrange,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Tutorial Singkat",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                }

                Text(
                    text = copy.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = copy.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onSkip,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Lewati",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Button(
                        onClick = onNext,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VibrantOrange,
                            contentColor = CardWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (step < 3) "Next" else "Selesai",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
