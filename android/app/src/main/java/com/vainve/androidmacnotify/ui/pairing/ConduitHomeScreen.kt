package com.vainve.androidmacnotify.ui.pairing

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vainve.androidmacnotify.OpenReceivedFileActivity
import com.vainve.androidmacnotify.data.LastSavedMacOutboundFile
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.ui.PairingUiState
import com.vainve.androidmacnotify.ui.discovery.DiscoveredMacDeviceUi
import com.vainve.androidmacnotify.ui.theme.RelayBlack
import com.vainve.androidmacnotify.ui.theme.RelayGreen
import com.vainve.androidmacnotify.ui.theme.RelayMono
import com.vainve.androidmacnotify.ui.theme.RelayPrimaryInk
import com.vainve.androidmacnotify.ui.theme.RelaySurface1
import com.vainve.androidmacnotify.ui.theme.RelayTextPrimary
import com.vainve.androidmacnotify.ui.transfer.SharedFileDeliveryStage
import com.vainve.androidmacnotify.ui.transfer.SharedFileTransferUi
import kotlinx.coroutines.delay
import java.util.Calendar

private val ConduitCanvas = RelayBlack
private val ConduitSignal = RelayGreen
private val ConduitPrimaryBg = RelayTextPrimary
private val ConduitPrimaryInk = RelayPrimaryInk
private val ConduitBorder = Color.White.copy(alpha = 0.11f)
private val ConduitSurface = Color.White.copy(alpha = 0.045f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConduitHomeScreen(
    uiState: PairingUiState,
    onSetRelayEnabled: (Boolean) -> Unit,
    onRefreshConnectionStatus: () -> Unit,
    onPickFilesRequested: () -> Unit,
    onSendClipboardText: (String) -> Unit,
    onRetrySharedFileTransfer: () -> Unit,
    onCancelSharedFileTransfer: () -> Unit,
    onDismissCompletedSharedFileTransfer: (String?) -> Unit,
    onRefreshMacOutboundFiles: () -> Unit,
    onReceiveAllMacOutboundFiles: () -> Unit,
    onDismissMacOutboundStatus: () -> Unit = {},
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onDeviceDisplayNameChange: (String) -> Unit,
    onSaveDraft: () -> Unit,
    onRegister: () -> Unit,
    onForgetMacRegistration: () -> Unit,
    onRefreshDiscovery: () -> Unit,
    onSelectDiscoveredDevice: (DiscoveredMacDeviceUi) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestPostNotificationsPermission: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSettingsSheet by remember { mutableStateOf(false) }
    var clipboardFeedback by remember { mutableStateOf<String?>(null) }
    var deliveryPulseKey by remember { mutableIntStateOf(0) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current

    val transfer = uiState.fileTransfer.sharedFileTransfer
    val transferId = transfer?.transferId
    val pendingMacFiles = uiState.fileTransfer.pendingMacOutboundFiles
    val outboundStatus = uiState.fileTransfer.macOutboundStatus
    val lastSavedMacFile = uiState.fileTransfer.lastSavedMacOutboundFile
    val hasSavedMacFileNotice = pendingMacFiles.isEmpty() &&
        !uiState.fileTransfer.isReceivingMacOutboundFile &&
        outboundStatus != null &&
        (outboundStatus.startsWith("已保存") || outboundStatus.startsWith("已自动保存"))

    LaunchedEffect(uiState.deviceToken, uiState.relayEnabled) {
        if (uiState.relayEnabled) {
            onRefreshConnectionStatus()
            onRefreshMacOutboundFiles()
        }
    }

    LaunchedEffect(transfer?.stage, transferId) {
        if (transfer?.stage == SharedFileDeliveryStage.Success) {
            deliveryPulseKey += 1
            delay(1_800L)
            onDismissCompletedSharedFileTransfer(transferId)
        }
    }

    LaunchedEffect(hasSavedMacFileNotice, outboundStatus) {
        if (hasSavedMacFileNotice) {
            deliveryPulseKey += 1
            delay(5_000L)
            onDismissMacOutboundStatus()
        }
    }

    LaunchedEffect(clipboardFeedback) {
        if (clipboardFeedback != null) {
            delay(2_000L)
            clipboardFeedback = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ConduitCanvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp),
        ) {
            // Top Bar: Mac target + subtle gear icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = uiState.macDisplayName.ifBlank { "Mac" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = ConduitPrimaryBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConduitTopIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "刷新连接与文件",
                        onClick = {
                            onRefreshConnectionStatus()
                            onRefreshMacOutboundFiles()
                        },
                    )
                    ConduitTopIconButton(
                        icon = Icons.Filled.Settings,
                        contentDescription = "连接与保活设置",
                        onClick = { showSettingsSheet = true },
                    )
                }
            }

            // Center 60%: Physical Optical Conduit Bridge
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val isOnline = uiState.relayEnabled &&
                    uiState.macReachabilityStatus == MacReachabilityStatus.Reachable
                val isConnecting = uiState.relayEnabled && (
                    uiState.macReachabilityStatus == MacReachabilityStatus.Unreachable ||
                        uiState.macReachabilityStatus == MacReachabilityStatus.Unknown
                    )

                PhysicalConduitBridge(
                    isRunning = uiState.relayEnabled,
                    isOnline = isOnline,
                    deliveryPulseKey = deliveryPulseKey,
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSetRelayEnabled(!uiState.relayEnabled)
                    },
                )

                Spacer(modifier = Modifier.height(26.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = conduitStatusTitle(uiState),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = ConduitPrimaryBg,
                    )
                    if (isConnecting) {
                        StaggeredBreathingDots()
                    }
                }

                val todayCount = countTodayRelays(uiState)
                if (todayCount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ConduitSurface,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                    ) {
                        Text(
                            text = "今日接力 $todayCount 次",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RelayMono,
                                fontFeatureSettings = "tnum",
                                fontSize = 11.5.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (uiState.relayEnabled) {
                        "轻点上方连线可随时暂停"
                    } else {
                        "轻点上方连线恢复接力"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )

                if (!uiState.systemReliability.notificationAccessEnabled) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenNotificationAccess),
                    ) {
                        Text(
                            text = "需要开启通知权限，才能读取短信验证码 →",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }

            // Bottom Unified Transfer Dock (Zero Bottom Navigation!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val registrationNotice = uiState.registration.status
                    .trim()
                    .takeIf { it.isNotEmpty() && uiState.registration.isRegistering || uiState.registration.requestId.isNotBlank() }
                registrationNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = ConduitSignal,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                clipboardFeedback?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }

                if (pendingMacFiles.isNotEmpty() || uiState.fileTransfer.isReceivingMacOutboundFile) {
                    IncomingMacFileCard(
                        fileCount = pendingMacFiles.size,
                        firstFileName = pendingMacFiles.firstOrNull()?.fileName,
                        statusText = outboundStatus,
                        isReceiving = uiState.fileTransfer.isReceivingMacOutboundFile,
                        onReceiveAll = onReceiveAllMacOutboundFiles,
                    )
                }

                AnimatedVisibility(
                    visible = hasSavedMacFileNotice,
                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(240)) + shrinkVertically(tween(240)),
                ) {
                    SavedMacFileNoticeCard(
                        title = outboundStatus.orEmpty(),
                        savedFile = lastSavedMacFile,
                        onOpen = {
                            val file = lastSavedMacFile
                            val isMultiple = (file?.savedCount ?: 1) > 1
                            val contentUri = if (isMultiple) {
                                null
                            } else {
                                file?.contentUri?.let { raw ->
                                    runCatching { Uri.parse(raw) }.getOrNull()
                                }
                            }
                            val fileName = file?.fileName.orEmpty()
                            val isApk = !isMultiple && (
                                fileName.endsWith(".apk", ignoreCase = true) ||
                                    outboundStatus.orEmpty().endsWith(".apk", ignoreCase = true)
                                )
                            runCatching {
                                context.startActivity(
                                    OpenReceivedFileActivity.createIntent(
                                        context = context,
                                        contentUri = contentUri,
                                        mimeType = if (isMultiple) null else file?.mimeType,
                                        isApk = isApk,
                                    )
                                )
                            }
                            onDismissMacOutboundStatus()
                        },
                        onDismiss = onDismissMacOutboundStatus,
                    )
                }

                if (transfer != null) {
                    OutboundTransferCompactCard(
                        transfer = transfer,
                        onRetry = onRetrySharedFileTransfer,
                        onCancel = onCancelSharedFileTransfer,
                        onDismiss = { onDismissCompletedSharedFileTransfer(transfer.transferId) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onPickFilesRequested,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ConduitPrimaryBg,
                            contentColor = ConduitPrimaryInk,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowUpward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "发送文件到 Mac",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ConduitSurface,
                        border = BorderStroke(1.dp, ConduitBorder),
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                val text = clipboardManager.getText()?.text?.trim()
                                if (text.isNullOrEmpty()) {
                                    clipboardFeedback = "剪贴板里还没有文本或链接"
                                } else {
                                    onSendClipboardText(text)
                                }
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = "发送剪贴板文本或链接到 Mac",
                                tint = ConduitPrimaryBg,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = RelaySurface1,
            contentColor = ConduitPrimaryBg,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "连接与后台保活",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ConduitPrimaryBg,
                    )
                    if (uiState.host.isNotBlank()) {
                        Text(
                            text = "${uiState.macDisplayName.ifBlank { "Mac" }} · ${uiState.host.trim()}:${uiState.port.trim()}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = RelayMono,
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                ReliabilitySettingsSection(
                    uiState = uiState,
                    onOpenNotificationAccess = onOpenNotificationAccess,
                    onRequestPostNotificationsPermission = onRequestPostNotificationsPermission,
                    onOpenBatteryOptimizationSettings = onOpenBatteryOptimizationSettings,
                )

                LocalDeviceNameCard(
                    uiState = uiState,
                    onDeviceDisplayNameChange = onDeviceDisplayNameChange,
                    onSaveDraft = onSaveDraft,
                )

                PairingTargetSelectionSection(
                    uiState = uiState,
                    onHostChange = onHostChange,
                    onPortChange = onPortChange,
                    onSaveDraft = onSaveDraft,
                    onRegister = {
                        onRegister()
                        showSettingsSheet = false
                    },
                    onRefreshDiscovery = onRefreshDiscovery,
                    onSelectDiscoveredDevice = onSelectDiscoveredDevice,
                    addressTextStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = RelayMono,
                        fontFeatureSettings = "tnum",
                    ),
                )

                DangerZoneCard(
                    macDisplayName = uiState.macDisplayName.ifBlank { "受信任 Mac" },
                    onForgetMacRegistration = {
                        showSettingsSheet = false
                        onForgetMacRegistration()
                    },
                )
            }
        }
    }
}

@Composable
private fun ConduitTopIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    // 48dp accessible touch target framing a crisp 38dp visual pill
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ConduitSurface,
            border = BorderStroke(1.dp, ConduitBorder),
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = ConduitPrimaryBg.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun StaggeredBreathingDots() {
    val transition = rememberInfiniteTransition(label = "BreathingDots")
    val firstAlpha by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "Dot1",
    )
    val secondAlpha by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, delayMillis = 200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "Dot2",
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(ConduitSignal.copy(alpha = firstAlpha)),
        )
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(ConduitSignal.copy(alpha = secondAlpha)),
        )
    }
}

@Composable
private fun PhysicalConduitBridge(
    isRunning: Boolean,
    isOnline: Boolean,
    deliveryPulseKey: Int,
    onClick: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ConduitPulse")
    val pulseFraction by infiniteTransition.animateFloat(
        initialValue = -0.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "PulseFraction",
    )

    val macNodeScale = remember { Animatable(1f) }
    val haloProgress = remember { Animatable(1f) }
    LaunchedEffect(deliveryPulseKey) {
        if (deliveryPulseKey > 0) {
            haloProgress.snapTo(0f)
            macNodeScale.animateTo(
                targetValue = 1.09f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            macNodeScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }
    LaunchedEffect(deliveryPulseKey) {
        if (deliveryPulseKey > 0) {
            haloProgress.snapTo(0f)
            haloProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ConduitSurface,
            border = BorderStroke(1.dp, ConduitBorder),
            modifier = Modifier.size(58.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Smartphone,
                    contentDescription = null,
                    tint = ConduitPrimaryBg.copy(alpha = if (isRunning) 0.92f else 0.42f),
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        // Curved Optical Arc Bridge echoing Option A app icon and Mac menu bar glyph
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .padding(bottom = 14.dp),
        ) {
            val start = Offset(0f, size.height * 0.82f)
            val end = Offset(size.width, size.height * 0.82f)
            val control = Offset(size.width * 0.5f, size.height * 0.04f)

            val arcPath = Path().apply {
                moveTo(start.x, start.y)
                quadraticTo(control.x, control.y, end.x, end.y)
            }

            val baseStroke = if (isRunning) {
                Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            } else {
                Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
                )
            }

            drawPath(
                path = arcPath,
                color = Color.White.copy(alpha = if (isRunning) 0.16f else 0.10f),
                style = baseStroke,
            )

            if (isOnline) {
                val measure = PathMeasure()
                measure.setPath(arcPath, false)
                val length = measure.length
                val segWidth = length * 0.38f
                val startDist = (length * pulseFraction - segWidth / 2f).coerceIn(0f, length)
                val stopDist = (length * pulseFraction + segWidth / 2f).coerceIn(0f, length)
                if (stopDist > startDist) {
                    val segmentPath = Path()
                    if (measure.getSegment(startDist, stopDist, segmentPath, true)) {
                        drawPath(
                            path = segmentPath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    ConduitSignal.copy(alpha = 0.95f),
                                    Color.Transparent,
                                ),
                                startX = size.width * (pulseFraction - 0.25f),
                                endX = size.width * (pulseFraction + 0.25f),
                            ),
                            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier.size(58.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (haloProgress.value < 0.99f) {
                val ringScale = 1f + haloProgress.value * 0.45f
                val ringAlpha = (1f - haloProgress.value) * 0.45f
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .scale(ringScale)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ConduitSignal.copy(alpha = ringAlpha * 0.35f)),
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isOnline) ConduitSignal.copy(alpha = 0.08f) else ConduitSurface,
                border = BorderStroke(
                    1.dp,
                    if (isOnline) ConduitSignal.copy(alpha = 0.36f) else ConduitBorder,
                ),
                modifier = Modifier
                    .size(58.dp)
                    .scale(macNodeScale.value),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.LaptopMac,
                        contentDescription = null,
                        tint = if (isOnline) ConduitSignal else ConduitPrimaryBg.copy(alpha = 0.42f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun IncomingMacFileCard(
    fileCount: Int,
    firstFileName: String?,
    statusText: String?,
    isReceiving: Boolean,
    onReceiveAll: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ConduitSignal.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, ConduitSignal.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = firstFileName ?: "来自 Mac 的文件",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ConduitPrimaryBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusText ?: if (fileCount > 1) "共 $fileCount 项待接收" else "待保存到手机下载目录",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = ConduitSignal.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!isReceiving) {
                Button(
                    onClick = onReceiveAll,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ConduitPrimaryBg,
                        contentColor = ConduitPrimaryInk,
                    ),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Text(
                        text = if (fileCount > 1) "全部接收" else "接收",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedMacFileNoticeCard(
    title: String,
    savedFile: LastSavedMacOutboundFile?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isMultiple = (savedFile?.savedCount ?: 1) > 1
    val isApk = !isMultiple && (
        savedFile?.fileName?.endsWith(".apk", ignoreCase = true) == true ||
            title.endsWith(".apk", ignoreCase = true)
        )
    val subtitle = when {
        isMultiple -> "已存入 下载/Android Mac Notify · 点击查看下载目录"
        isApk -> "已保存 · 点击立即安装"
        else -> "已存入 下载/Android Mac Notify · 点击打开"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(16.dp),
        color = ConduitSignal.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, ConduitSignal.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ConduitPrimaryBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ConduitSignal.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "关闭提示",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun OutboundTransferCompactCard(
    transfer: SharedFileTransferUi,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isFailed = transfer.stage == SharedFileDeliveryStage.Failed ||
        transfer.stage == SharedFileDeliveryStage.Cancelled
    val borderColor = if (isFailed) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
    } else {
        ConduitBorder
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF15161A),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = transfer.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ConduitPrimaryBg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (transfer.canCancel) {
                    TextButton(onClick = onCancel) {
                        Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (transfer.canRetry) {
                    TextButton(onClick = onRetry) {
                        Text("重试", color = ConduitPrimaryBg)
                    }
                } else {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "关闭",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onDismiss),
                    )
                }
            }

            Text(
                text = transfer.message,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val percent = transfer.progressPercent
            if (transfer.stage == SharedFileDeliveryStage.Sending ||
                transfer.stage == SharedFileDeliveryStage.Preparing
            ) {
                if (percent != null) {
                    LinearProgressIndicator(
                        progress = { (percent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = ConduitPrimaryBg,
                        trackColor = Color.White.copy(alpha = 0.10f),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = ConduitPrimaryBg,
                        trackColor = Color.White.copy(alpha = 0.10f),
                    )
                }
            }
        }
    }
}

private fun conduitStatusTitle(uiState: PairingUiState): String {
    if (!uiState.relayEnabled) return "已暂停"
    return when (uiState.macReachabilityStatus) {
        MacReachabilityStatus.Reachable -> "已连接"
        MacReachabilityStatus.MacPaused -> "Mac 端已暂停"
        MacReachabilityStatus.AuthFailed -> "需要重新配对"
        MacReachabilityStatus.Unreachable -> "正在重连"
        MacReachabilityStatus.Paused -> "已暂停"
        MacReachabilityStatus.Unknown -> "正在确认连接"
    }
}

private fun countTodayRelays(uiState: PairingUiState): Int {
    val calendar = Calendar.getInstance()
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    val startOfDay = calendar.timeInMillis
    calendar.add(Calendar.DATE, 1)
    val endOfDay = calendar.timeInMillis
    return uiState.recentRelayActivities.count { it.relayedAt in startOfDay until endOfDay }
}
