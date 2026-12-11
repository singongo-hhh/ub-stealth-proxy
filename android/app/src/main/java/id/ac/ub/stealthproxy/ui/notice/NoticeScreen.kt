package id.ac.ub.stealthproxy.ui.notice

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
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ac.ub.stealthproxy.R
import id.ac.ub.stealthproxy.ui.theme.CardWhite
import id.ac.ub.stealthproxy.ui.theme.CharcoalDark
import id.ac.ub.stealthproxy.ui.theme.DeepOrange
import id.ac.ub.stealthproxy.ui.theme.SoftOrangeTint
import id.ac.ub.stealthproxy.ui.theme.VibrantOrange
import id.ac.ub.stealthproxy.ui.theme.WarmAppBg
import id.ac.ub.stealthproxy.ui.theme.WarmInk
import id.ac.ub.stealthproxy.ui.theme.WarmMuted
import id.ac.ub.stealthproxy.ui.theme.editorialTwoTone

@Composable
fun NoticeScreen(
    initialHideNotice: Boolean,
    onContinue: (hideNoticeChecked: Boolean) -> Unit
) {
    var hideNoticeChecked by rememberSaveable(initialHideNotice) {
        mutableStateOf(initialHideNotice)
    }

    val noticeBackground = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to Color(0xFFF7E3CE),
            0.46f to WarmAppBg,
            1.0f to WarmAppBg
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(noticeBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 18.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Hero Centerpiece: 168.dp mascot with two ultra-thin concentric rings
            Box(
                modifier = Modifier
                    .size(224.dp)
                    .border(1.dp, VibrantOrange.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(198.dp)
                        .border(1.dp, VibrantOrange.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(174.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.80f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.brone_mask_head),
                            contentDescription = "Maskot Brone",
                            modifier = Modifier.size(168.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = editorialTwoTone("Akses Brone", "Tanpa Ribet"),
                fontSize = 28.sp,
                lineHeight = 34.sp,
                letterSpacing = (-0.8).sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Bypass portal berlapis dan koneksi VPN penuh yang memperlambat aplikasi lain.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                color = WarmMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 10.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = CardWhite,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    NoticePointRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Rotasi Config 30 Hari",
                        description = "WireGuard dari vpn.ub.ac.id wajib diperbarui tiap 30 hari."
                    )

                    HorizontalDivider(
                        color = Color(0xFFF5EFEA),
                        thickness = 1.dp
                    )

                    NoticePointRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "Split-Tunnel Khusus Brone",
                        description = "Hanya trafik brone.ub.ac.id lewat jalur kampus; aplikasi lain tetap normal."
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { hideNoticeChecked = !hideNoticeChecked }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = hideNoticeChecked,
                    onCheckedChange = { hideNoticeChecked = it },
                    colors = CheckboxDefaults.colors(
                        checkedColor = VibrantOrange,
                        uncheckedColor = WarmMuted,
                        checkmarkColor = CardWhite
                    )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Jangan tunjukkan lagi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmInk,
                    fontWeight = FontWeight.Medium
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(CircleShape)
                    .clickable { onContinue(hideNoticeChecked) },
                shape = CircleShape,
                color = CharcoalDark,
                shadowElevation = 4.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Lanjut ke Dashboard",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CardWhite
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(VibrantOrange),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Lanjut",
                            tint = CardWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticePointRow(
    icon: ImageVector,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(SoftOrangeTint),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = DeepOrange,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = WarmInk,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Normal,
                color = WarmMuted
            )
        }
    }
}
