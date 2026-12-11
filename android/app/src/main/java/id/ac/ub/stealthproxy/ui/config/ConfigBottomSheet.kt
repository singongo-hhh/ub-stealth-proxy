package id.ac.ub.stealthproxy.ui.config

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ac.ub.stealthproxy.ui.theme.CardBorder
import id.ac.ub.stealthproxy.ui.theme.CardWhite
import id.ac.ub.stealthproxy.ui.theme.DeepOrange
import id.ac.ub.stealthproxy.ui.theme.SoftOrangeTint
import id.ac.ub.stealthproxy.ui.theme.VibrantOrange
import id.ac.ub.stealthproxy.ui.theme.WarmAppBg
import id.ac.ub.stealthproxy.ui.theme.WarmInk
import id.ac.ub.stealthproxy.ui.theme.WarmMuted
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigBottomSheet(
    onDismiss: () -> Unit,
    isValidConfigText: (String) -> Boolean,
    onSaveText: suspend (String) -> Result<Unit>,
    onImportFileClick: () -> Unit,
    onOpenVpnPortalDirect: () -> Unit,
    onConfigSavedSuccess: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var configText by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isValid = remember(configText) {
        configText.isNotBlank() && isValidConfigText(configText)
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = WarmAppBg,
        contentColor = WarmInk,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .imePadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pasang Config WireGuard",
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tempel teks config atau pilih file .conf UB Anda",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmMuted
                    )
                }
                IconButton(
                    onClick = { if (!isSaving) onDismiss() }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup",
                        tint = WarmMuted
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CardWhite,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tempel Teks .conf",
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmInk
                            )
                            Text(
                                text = "Disimpan lokal secara aman di perangkat",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmMuted
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            onClick = {
                                val pasted = clipboardManager.getText()?.text
                                if (!pasted.isNullOrBlank()) {
                                    configText = pasted
                                    errorMessage = null
                                } else {
                                    errorMessage = "Clipboard kosong atau tidak berisi teks config."
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = SoftOrangeTint,
                            border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = null,
                                    tint = DeepOrange,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Tempel dari Clipboard",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DeepOrange
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = configText,
                        onValueChange = {
                            configText = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 5,
                        maxLines = 8,
                        enabled = !isSaving,
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = WarmInk
                        ),
                        placeholder = {
                            Text(
                                text = "[Interface]\nPrivateKey = ...\nAddress = ...\n\n[Peer]\nPublicKey = ...\nEndpoint = ...",
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = WarmMuted.copy(alpha = 0.6f)
                                )
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VibrantOrange,
                            unfocusedBorderColor = CardBorder,
                            cursorColor = VibrantOrange,
                            focusedContainerColor = WarmAppBg.copy(alpha = 0.45f),
                            unfocusedContainerColor = WarmAppBg.copy(alpha = 0.45f)
                        )
                    )

                    if (configText.isNotBlank()) {
                        ValidationStatusBadge(isValid = isValid)
                    }

                    if (errorMessage != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFFFFF1F2),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFFECDD3))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFBE123C),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFBE123C)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val result = onSaveText(configText)
                                isSaving = false
                                result.onSuccess {
                                    onConfigSavedSuccess()
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Gagal menyimpan konfigurasi WireGuard."
                                }
                            }
                        },
                        enabled = isValid && !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VibrantOrange,
                            contentColor = Color.White,
                            disabledContainerColor = VibrantOrange.copy(alpha = 0.35f),
                            disabledContentColor = Color.White.copy(alpha = 0.8f)
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Menyimpan...",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Simpan Config",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Text(
                text = "Opsi Lainnya",
                style = MaterialTheme.typography.labelMedium,
                color = WarmMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            OutlinedButton(
                onClick = onImportFileClick,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, CardBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CardWhite,
                    contentColor = WarmInk
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SoftOrangeTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileOpen,
                            contentDescription = null,
                            tint = VibrantOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Import File .conf",
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmInk
                        )
                        Text(
                            text = "Pilih file WireGuard (.conf) dari penyimpanan",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmMuted
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenVpnPortalDirect,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, CardBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CardWhite,
                    contentColor = WarmInk
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE0F2FE)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = Color(0xFF0077B6),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Buka vpn.ub.ac.id",
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmInk
                        )
                        Text(
                            text = "Mode Direct / Bypass Proxy untuk mengunduh config UB",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ValidationStatusBadge(isValid: Boolean) {
    val bgColor = if (isValid) Color(0xFFECFDF5) else Color(0xFFFFFBEB)
    val borderColor = if (isValid) Color(0xFFA7F3D0) else Color(0xFFFDE68A)
    val contentColor = if (isValid) Color(0xFF065F46) else Color(0xFF92400E)
    val icon = if (isValid) Icons.Rounded.CheckCircle else Icons.Rounded.Info
    val label = if (isValid) {
        "Format valid ([Interface] & [Peer] terdeteksi)"
    } else {
        "Pastikan memuat [Interface] (PrivateKey) dan [Peer] (Endpoint)"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}

@Composable
fun PostSaveAutoOpenDialog(
    onChooseAutoOpen: () -> Unit,
    onChooseStayDashboard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onChooseStayDashboard,
        containerColor = CardWhite,
        titleContentColor = WarmInk,
        textContentColor = WarmMuted,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF10B981),
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text(
                text = "Config Tersimpan",
                style = MaterialTheme.typography.titleLarge,
                color = WarmInk,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Config tersimpan. Di sesi selanjutnya, mau langsung diarahkan ke Brone tanpa lewat Dashboard?",
                style = MaterialTheme.typography.bodyMedium,
                color = WarmMuted
            )
        },
        confirmButton = {
            Button(
                onClick = onChooseAutoOpen,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VibrantOrange,
                    contentColor = Color.White
                )
            ) {
                Text("Ya, langsung ke Brone")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onChooseStayDashboard,
                colors = ButtonDefaults.textButtonColors(contentColor = WarmInk)
            ) {
                Text("Tetap lewat Dashboard")
            }
        }
    )
}
