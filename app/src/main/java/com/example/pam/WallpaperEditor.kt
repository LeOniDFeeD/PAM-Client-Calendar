package com.example.pam

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun FullScreenWallpaperEditor(
    bitmap: Bitmap,
    initialSettings: WallpaperSettings,
    isDark: Boolean,
    headerColor: Color,
    storage: StorageManager,
    onDismiss: () -> Unit,
    onApply: (WallpaperSettings) -> Unit
) {
    val toneMagnet = 0.06f
    val blurMagnet = 0.05f
    val angleMagnet = 5f
    val centerMagnet = 0.025f

    val haptic = LocalHapticFeedback.current
    var settings by remember { mutableStateOf(initialSettings) }
    var dimText by remember { mutableStateOf((initialSettings.dim * 100).roundToInt().toString()) }
    var blurText by remember { mutableStateOf((initialSettings.blur * 100).roundToInt().toString()) }
    var snapX by remember { mutableStateOf(false) }
    var snapY by remember { mutableStateOf(false) }
    var snapAngle by remember { mutableStateOf(false) }

    fun updateDim(newVal: Float, useMagnet: Boolean) {
        var clamped = newVal.coerceIn(-0.85f, 0.85f)
        if (useMagnet && abs(clamped) <= toneMagnet) clamped = 0f
        val oldPct = (settings.dim * 100).roundToInt()
        val newPct = (clamped * 100).roundToInt()
        if (newPct == 0 && oldPct != 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        settings = settings.copy(dim = clamped)
        dimText = newPct.toString()
    }

    fun updateBlur(newVal: Float, useMagnet: Boolean) {
        var clamped = newVal.coerceIn(0f, 1f)
        if (useMagnet && clamped <= blurMagnet) clamped = 0f
        val oldPct = (settings.blur * 100).roundToInt()
        val newPct = (clamped * 100).roundToInt()
        if (newPct == 0 && oldPct != 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        settings = settings.copy(blur = clamped)
        blurText = newPct.toString()
    }
    fun snapAngleToAxis(rawAngle: Float): Float {
        var norm = rawAngle % 360f
        if (norm < 0f) norm += 360f
        val axes = listOf(0f, 90f, 180f, 270f, 360f)
        for (axis in axes) {
            if (abs(norm - axis) <= angleMagnet) {
                return if (axis == 360f) 0f else axis
            }
        }
        return norm
    }

    val previewBmp = remember(bitmap, settings.blur) { storage.applyBlur(bitmap, settings.blur) }
    val backdropBmp = remember(bitmap) { storage.applyBlur(bitmap, 0.9f) }
    val config = LocalConfiguration.current
    val screenRatio = (config.screenWidthDp.toFloat() / config.screenHeightDp.toFloat()).coerceIn(0.4f, 0.7f)
    var frameSize by remember { mutableStateOf(IntSize.Zero) }
    val dimPct = (settings.dim * 100).roundToInt()
    val toneTitle = when {
        dimPct < 0 -> "Затемнение"
        dimPct > 0 -> "Осветление"
        else -> "Тон (оригинал)"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF121212))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Настройка фона", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalIconButton(
                        onClick = { settings = settings.copy(rotation = (settings.rotation + 90f) % 360f) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Повернуть на 90°", modifier = Modifier.size(18.dp))
                    }
                    FilledTonalIconButton(
                        onClick = { settings = settings.copy(flipX = !settings.flipX) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Default.Flip, contentDescription = "Отразить", modifier = Modifier.size(18.dp))
                    }
                    TextButton(
                        onClick = { settings = settings.copy(scale = 1f, offsetX = 0f, offsetY = 0f, rotation = 0f, flipX = false) },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("Сброс", color = Color(0xFF64B5F6), fontSize = 13.sp)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, rotationChange ->
                            val newScale = (settings.scale * zoom).coerceIn(0.45f, 4.0f)
                            val w = if (frameSize.width > 0) frameSize.width.toFloat() else 300f
                            val h = if (frameSize.height > 0) frameSize.height.toFloat() else 600f
                            var nx = (settings.offsetX + pan.x / w).coerceIn(-1.5f, 1.5f)
                            var ny = (settings.offsetY + pan.y / h).coerceIn(-1.5f, 1.5f)

                            val hitX = abs(nx) <= centerMagnet
                            val hitY = abs(ny) <= centerMagnet
                            if (hitX) nx = 0f
                            if (hitY) ny = 0f
                            if ((hitX && !snapX) || (hitY && !snapY)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            snapX = hitX
                            snapY = hitY

                            val rawRot = settings.rotation + rotationChange
                            val snappedRot = snapAngleToAxis(rawRot)
                            val isAxis = snappedRot in listOf(0f, 90f, 180f, 270f)
                            if (isAxis && !snapAngle) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            snapAngle = isAxis

                            settings = settings.copy(scale = newScale, offsetX = nx, offsetY = ny, rotation = snappedRot)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(screenRatio)
                        .onSizeChanged { frameSize = it }
                        .clipToBounds()
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f))
                ) {
                    Image(
                        bitmap = backdropBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Image(
                        bitmap = previewBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = settings.scale * (if (settings.flipX) -1f else 1f),
                                scaleY = settings.scale,
                                rotationZ = settings.rotation,
                                translationX = settings.offsetX * frameSize.width,
                                translationY = settings.offsetY * frameSize.height
                            )
                    )
                    if (snapX || snapAngle) {
                        Box(modifier = Modifier.fillMaxHeight().width(1.dp).background(Color(0xFF64B5F6).copy(alpha = 0.85f)).align(Alignment.Center))
                    }
                    if (snapY || snapAngle) {
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF64B5F6).copy(alpha = 0.85f)).align(Alignment.Center))
                    }
                    val previewOverlay = if (settings.dim < 0f) Color.Black.copy(alpha = abs(settings.dim)) else Color.White.copy(alpha = settings.dim)
                    Box(modifier = Modifier.fillMaxSize().background(previewOverlay))
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.fillMaxWidth().height(22.dp).background(headerColor).padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
                            Text("p.a.m", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Декабрь: 12500 ₽", color = if (isDark) Color.White else Color(0xFF1C1B1F), fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(3) { Box(modifier = Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(4.dp)).background(headerColor)) }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(5) { r ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    repeat(7) { c ->
                                        val num = r * 7 + c + 1
                                        if (num <= 31) {
                                            Column(
                                                modifier = Modifier.weight(1f).aspectRatio(0.95f).clip(RoundedCornerShape(4.dp)).background((if (isDark) DarkCardGray else Color(0xFFECEFF1)).copy(alpha = 0.85f)),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text("$num", color = if (isDark) Color.White else Color(0xFF1C1B1F), fontSize = 6.sp, fontWeight = FontWeight.Bold)
                                                if (num % 3 == 0) Box(modifier = Modifier.size(2.5.dp).clip(CircleShape).background(if (isDark) Color(0xFF64B5F6) else LightHeaderBlue))
                                            }
                                        } else Spacer(modifier = Modifier.weight(1f).aspectRatio(0.95f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("$toneTitle:", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = dimText,
                        onValueChange = { raw ->
                            val clean = raw.filterIndexed { idx, c -> c.isDigit() || (c == '-' && idx == 0) }.take(3)
                            dimText = clean
                            val parsed = clean.toIntOrNull()
                            if (parsed != null) settings = settings.copy(dim = (parsed.coerceIn(-85, 85)) / 100f)
                        },
                        modifier = Modifier.width(68.dp).height(46.dp),
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )
                    Text(" %", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(onClick = { updateDim(((settings.dim * 100).roundToInt() - 1) / 100f, false) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Remove, contentDescription = "Минус", modifier = Modifier.size(18.dp))
                }
                Slider(value = settings.dim, onValueChange = { updateDim(it, true) }, valueRange = -0.85f..0.85f, modifier = Modifier.weight(1f))
                FilledTonalIconButton(onClick = { updateDim(((settings.dim * 100).roundToInt() + 1) / 100f, false) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "Плюс", modifier = Modifier.size(18.dp))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Размытие:", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = blurText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(3)
                            blurText = clean
                            val parsed = clean.toIntOrNull()
                            if (parsed != null) settings = settings.copy(blur = (parsed.coerceIn(0, 100)) / 100f)
                        },
                        modifier = Modifier.width(68.dp).height(46.dp),
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )
                    Text(" %", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(onClick = { updateBlur(((settings.blur * 100).roundToInt() - 1) / 100f, false) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Remove, contentDescription = "Минус", modifier = Modifier.size(18.dp))
                }
                Slider(value = settings.blur, onValueChange = { updateBlur(it, true) }, valueRange = 0f..1f, modifier = Modifier.weight(1f))
                FilledTonalIconButton(onClick = { updateBlur(((settings.blur * 100).roundToInt() + 1) / 100f, false) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "Плюс", modifier = Modifier.size(18.dp))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(12.dp)) {
                    Text("Отмена", color = Color.White)
                }
                Button(
                    onClick = {
                        val finalDim = (dimText.toIntOrNull()?.coerceIn(-85, 85)?.div(100f)) ?: settings.dim
                        val finalBlur = (blurText.toIntOrNull()?.coerceIn(0, 100)?.div(100f)) ?: settings.blur
                        onApply(settings.copy(dim = finalDim, blur = finalBlur))
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = headerColor)
                ) {
                    Text("Применить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
