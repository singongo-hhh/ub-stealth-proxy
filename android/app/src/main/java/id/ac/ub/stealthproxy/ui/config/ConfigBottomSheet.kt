package id.ac.ub.stealthproxy.ui.config

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileOpen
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ac.ub.stealthproxy.ui.theme.CardBorder
import id.ac.ub.stealthproxy.ui.theme.CardWhite
import id.ac.ub.stealthproxy.ui.theme.CharcoalDark
import id.ac.ub.stealthproxy.ui.theme.DeepOrange
import id.ac.ub.stealthproxy.ui.theme.SoftOrangeTint
import id.ac.ub.stealthproxy.ui.theme.VibrantOrange
import id.ac.ub.stealthproxy.ui.theme.WarmAppBg
import id.ac.ub.stealthproxy.ui.theme.WarmInk
import id.ac.ub.stealthproxy.ui.theme.WarmMuted
import kotlinx.coroutines.delay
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
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var configText by remember { mutableStateOf("") }
    var hasInteracted by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var justPasted by remember { mutableStateOf(false) }

    LaunchedEffect(justPasted) {
        if (justPasted) {
            delay(1200)
            justPasted = false
        }
    }

    val isValid = remember(configText) {
        configText.isNotBlank() &&
            configText.contains("[Interface]", ignoreCase = true) &&
            configText.contains("[Peer]", ignoreCase = true) &&
            isValidConfigText(configText)
    }

    val displayedError = errorMessage ?: if (hasInteracted && configText.isNotBlank() && !isValid) {
        "Format config WireGuard tidak valid"
    } else {
        null
    }

    val pasteChipBg by animateColorAsState(
        targetValue = if (justPasted) Color(0xFFECFDF5) else SoftOrangeTint,
        animationSpec = tween(durationMillis = 200),
        label = "pasteChipBg"
    )
    val pasteChipContent by animateColorAsState(
        targetValue = if (justPasted) Color(0xFF059669) else DeepOrange,
        animationSpec = tween(durationMillis = 200),
        label = "pasteChipContent"
    )
    val saveBtnColor by animateColorAsState(
        targetValue = if (isValid && !isSaving) VibrantOrange else VibrantOrange.copy(alpha = 0.45f),
        animationSpec = tween(durationMillis = 220),
        label = "saveBtnColor"
    )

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
                        text = "Pasang Config",
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Unggah file .conf dari vpn.ub.ac.id",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmMuted
                    )
                }

                IconButton(onClick = { if (!isSaving) onDismiss() }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup",
                        tint = WarmMuted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onImportFileClick,
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CharcoalDark,
                        contentColor = CardWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pilih File .conf",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenVpnPortalDirect,
                    enabled = !isSaving,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardWhite,
                        contentColor = DeepOrange
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Text(
                        text = "vpn.ub.ac.id",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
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
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Teks WireGuard",
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmInk
                        )

                        Surface(
                            onClick = {
                                val pasted = clipboardManager.getText()?.text
                                if (!pasted.isNullOrBlank()) {
                                    configText = pasted
                                    hasInteracted = true
                                    errorMessage = null
                                    justPasted = true
                                } else {
                                    errorMessage = "Clipboard kosong."
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = pasteChipBg
                        ) {
                            AnimatedContent(
                                targetState = justPasted,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(150)) togetherWith
                                        fadeOut(animationSpec = tween(120))
                                },
                                label = "pasteChipState"
                            ) { pasted ->
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (pasted) Icons.Rounded.Check else Icons.Rounded.ContentPaste,
                                        contentDescription = null,
                                        tint = pasteChipContent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (pasted) "Tertempel" else "Tempel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = pasteChipContent
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = configText,
                        onValueChange = {
                            configText = it
                            hasInteracted = true
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 7,
                        enabled = !isSaving,
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = WarmInk
                        ),
                        placeholder = {
                            Text(
                                text = "[Interface] ...",
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = WarmMuted.copy(alpha = 0.6f)
                                )
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VibrantOrange,
                            unfocusedBorderColor = CardBorder,
                            cursorColor = VibrantOrange,
                            focusedContainerColor = WarmAppBg.copy(alpha = 0.45f),
                            unfocusedContainerColor = WarmAppBg.copy(alpha = 0.45f)
                        )
                    )

                    AnimatedVisibility(
                        visible = displayedError != null,
                        enter = fadeIn(animationSpec = tween(180)) + expandVertically(animationSpec = tween(200)),
                        exit = fadeOut(animationSpec = tween(140)) + shrinkVertically(animationSpec = tween(180))
                    ) {
                        Text(
                            text = displayedError.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFBE123C),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            hasInteracted = true
                            if (!isValid) {
                                errorMessage = "Format config WireGuard tidak valid"
                                return@Button
                            }
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val result = onSaveText(configText)
                                isSaving = false
                                result.onSuccess {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onConfigSavedSuccess()
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Format config WireGuard tidak valid"
                                }
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = saveBtnColor,
                            contentColor = Color.White,
                            disabledContainerColor = saveBtnColor,
                            disabledContentColor = Color.White.copy(alpha = 0.8f)
                        )
                    ) {
                        AnimatedContent(
                            targetState = isSaving,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(160)) togetherWith
                                    fadeOut(animationSpec = tween(120))
                            },
                            label = "saveBtnContent"
                        ) { saving ->
                            if (saving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = "Simpan",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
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
