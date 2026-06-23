package com.example.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CustomDhikr
import com.example.data.DhikrData
import com.example.data.DhikrItem
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DhikrHomeScreen(
    viewModel: DhikrViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    // State bindings
    val stats by viewModel.userStats.collectAsState()
    val isEvening by viewModel.isEveningMode.collectAsState()
    val customDhikrs by viewModel.customDhikrs.collectAsState()

    val showReward by viewModel.showRewardDialog.collectAsState()
    val showUniverseCompleted by viewModel.showUniverseCompleted.collectAsState()

    val activeTasbihText by viewModel.activeTasbihText.collectAsState()
    val activeTasbihTarget by viewModel.activeTasbihTarget.collectAsState()
    val activeTasbihSessionCount by viewModel.activeTasbihSessionCount.collectAsState()

    val floatingWords by viewModel.floatingWordQueue.collectAsState()

    // Select active list
    val activeList = if (isEvening) DhikrData.EVENING_DHIKRS else DhikrData.MORNING_DHIKRS
    val activeIndex = (if (isEvening) stats.eveningDhikrIndex else stats.morningDhikrIndex) % activeList.size
    val activeItem = activeList[activeIndex]
    val activeCompletedCount = if (isEvening) stats.eveningDhikrCompletedCount else stats.morningDhikrCompletedCount

    // Layout flags
    var isDhikrExpanded by remember { mutableStateOf(false) }
    var isMisbahaOpen by remember { mutableStateOf(false) }
    var showCustomTasbihCreator by remember { mutableStateOf(false) }

    // Floating text items manager structures
    var activeFloatingItems by remember { mutableStateOf(emptyList<FloatingItemState>()) }

    // Listener to inject floating keywords
    LaunchedEffect(floatingWords) {
        if (floatingWords.isNotEmpty()) {
            val nextWord = floatingWords.first()
            activeFloatingItems = activeFloatingItems + FloatingItemState(
                id = System.nanoTime(),
                text = nextWord,
                color = intColorFromHex(activeItem.col)
            )
            viewModel.popFloatingWord()
        }
    }

    // Star twinkles simulation
    val starTwinkleTransition = rememberInfiniteTransition(label = "stars")
    val starAlphaMultiplier by starTwinkleTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stars_twinkle"
    )

    // Player bounce animation trigger
    var playerBounceTrigger by remember { mutableStateOf(0) }
    val playerBounceTranslationY by animateFloatAsState(
        targetValue = if (playerBounceTrigger % 2 == 1) -25f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bounce"
    )

    LaunchedEffect(activeCompletedCount) {
        playerBounceTrigger++
    }

    // Ensure state synced if we toggle modes
    LaunchedEffect(isEvening) {
        isDhikrExpanded = false
    }

    // Vibrator wrapper
    val triggerVibration: () -> Unit = {
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(20)
                }
            } else {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } catch (e: Exception) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(DarkDeepBg),
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Panel
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Time period toggle button
                    FilledTonalButton(
                        onClick = {
                            viewModel.toggleEveningMode()
                            triggerVibration()
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isEvening) Color(0xFF162544) else Color(0xFF53411A),
                            contentColor = SoftText
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("mode_toggle")
                    ) {
                        Text(
                            text = if (isEvening) "🌙 أذكار المساء" else "☀️ أذكار الصباح",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Streak and Title row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("🔥", fontSize = 16.sp)
                                Text(
                                    text = "${stats.activeStreak} يوم",
                                    color = GoldLight,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = "أذكار الجنة",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = GoldLight,
                            fontFamily = FontFamily.Serif
                        )
                    }
                }

                // HUD Stats row
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "الدرجة الحالية",
                                color = GrayText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${activeIndex + 1}",
                                    color = GoldLight,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(text = " / ${activeList.size}", color = SoftText, fontSize = 12.sp)
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "مرات التكرار",
                                color = GrayText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$activeCompletedCount / ${activeItem.c}",
                                color = intColorFromHex(activeItem.col),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "رحلتك الإجمالية",
                                color = GrayText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val totalOfTapsDone = activeList.take(activeIndex).sumOf { it.c } + activeCompletedCount
                            val totalOfTapsRequired = activeList.sumOf { it.c }
                            Text(
                                text = "$totalOfTapsDone / $totalOfTapsRequired تكرار",
                                color = SoftText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Game Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val groundY = h - 35f

                        // 1. Draw Background Sky Gradient
                        val skyColorStart = if (isEvening) Color(0xFF04060C) else Color(0xFF0C1D36)
                        val skyColorEnd = if (isEvening) Color(0xFF0F1A2B) else Color(0xFF1E3A5F)
                        drawRect(
                            brush = Brush.verticalGradient(listOf(skyColorStart, skyColorEnd)),
                            size = size
                        )

                        // 2. Draw Twinkling Stars
                        val randomStars = listOf(
                            Offset(w * 0.1f, h * 0.2f), Offset(w * 0.15f, h * 0.4f),
                            Offset(w * 0.25f, h * 0.15f), Offset(w * 0.3f, h * 0.35f),
                            Offset(w * 0.45f, h * 0.25f), Offset(w * 0.5f, h * 0.1f),
                            Offset(w * 0.65f, h * 0.3f), Offset(w * 0.72f, h * 0.15f),
                            Offset(w * 0.85f, h * 0.4f), Offset(w * 0.9f, h * 0.2f),
                            Offset(w * 0.55f, h * 0.45f), Offset(w * 0.35f, h * 0.5f)
                        )
                        randomStars.forEach { offset ->
                            drawCircle(
                                color = Color.White,
                                radius = 1.5f,
                                center = offset,
                                alpha = starAlphaMultiplier
                            )
                        }

                        // 3. Draw Moon / Sun
                        if (isEvening) {
                            // Crescent Golden Moon
                            drawCircle(
                                color = GoldLight,
                                radius = 15f,
                                center = Offset(w - 70f, 50f)
                            )
                            drawCircle(
                                color = skyColorStart,
                                radius = 15f,
                                center = Offset(w - 78f, 44f)
                            )
                        } else {
                            // Bright Glowing Morning Sun Outline
                            drawCircle(
                                color = Color(0xFFFFB74D),
                                radius = 18f,
                                center = Offset(w - 70f, 50f)
                            )
                            drawCircle(
                                color = Color(0xFFFFF176),
                                radius = 14f,
                                center = Offset(w - 70f, 50f)
                            )
                        }

                        // 4. Draw Ground
                        drawRect(
                            color = Color(0xFF17291F),
                            topLeft = Offset(0f, groundY),
                            size = Size(w, h - groundY)
                        )
                        drawLine(
                            color = GoldPrimary.copy(alpha = 0.5f),
                            start = Offset(0f, groundY),
                            end = Offset(w, groundY),
                            strokeWidth = 2f
                        )

                        // 5. Draw Mosque Arch Gate (Mihrab) on far right
                        val mihrabWidth = 55f
                        val mihrabHeight = 90f
                        val mihrabX = w - 85f
                        val mihrabY = groundY - mihrabHeight

                        // Arch base background shadow
                        drawRoundRect(
                            color = Color(0xFF0F1E16),
                            topLeft = Offset(mihrabX, mihrabY),
                            size = Size(mihrabWidth, mihrabHeight),
                            cornerRadius = CornerRadius(25f, 25f)
                        )

                        // Golden glowing details
                        drawRoundRect(
                            color = if (activeIndex >= activeList.size - 1 && activeCompletedCount >= activeItem.c) GoldPrimary else GoldPrimary.copy(alpha = 0.4f),
                            topLeft = Offset(mihrabX - 1f, mihrabY - 1f),
                            size = Size(mihrabWidth + 2f, mihrabHeight + 2f),
                            cornerRadius = CornerRadius(25f, 25f),
                            style = Stroke(width = 3f)
                        )

                        // Dome outline on top of the Mihrab
                        val domePath = Path().apply {
                            moveTo(mihrabX, mihrabY)
                            quadraticTo(mihrabX + mihrabWidth / 2, mihrabY - 24f, mihrabX + mihrabWidth, mihrabY)
                        }
                        drawPath(
                            path = domePath,
                            color = GoldPrimary.copy(alpha = 0.3f)
                        )

                        // Small gold crescent on dome top
                        drawCircle(
                            color = GoldLight,
                            radius = 3f,
                            center = Offset(mihrabX + mihrabWidth / 2, mihrabY - 24f)
                        )

                        // Draw level requirements count banner above door
                        val remText = "${activeItem.c - activeCompletedCount} المتبقي"
                        // Since text needs native layout, drawing simple indicator lights below
                        val lightsCount = activeItem.c.coerceAtMost(15)
                        for (i in 0 until lightsCount) {
                            val lightX = mihrabX + (mihrabWidth / (lightsCount + 1)) * (i + 1)
                            val lightY = mihrabY - 8f
                            val isCompletedLight = activeCompletedCount > (i * (activeItem.c.toFloat() / lightsCount))
                            drawCircle(
                                color = if (isCompletedLight) intColorFromHex(activeItem.col) else Color.DarkGray,
                                radius = 2.5f,
                                center = Offset(lightX, lightY)
                            )
                        }

                        // 6. Draw Stairs (Degrees of Paradise)
                        // Escalates from X=40 to MihrabX
                        val startX = 40f
                        val endX = mihrabX - 25f
                        val stairsCount = 18
                        val stepW = (endX - startX) / stairsCount
                        val stairsMaxHeight = 55f

                        for (i in 0 until stairsCount) {
                            val stepX = startX + i * stepW
                            val stepRiseHeight = (stairsMaxHeight / stairsCount) * (i + 1)
                            val stepY = groundY - stepRiseHeight

                            val ratioPassed = i.toFloat() / stairsCount
                            val listRatioProgress = (activeIndex.toFloat()) / activeList.size
                            val isStepLit = listRatioProgress >= ratioPassed

                            // Step outline
                            drawRoundRect(
                                color = if (isStepLit) intColorFromHex(activeItem.col).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.05f),
                                topLeft = Offset(stepX, stepY),
                                size = Size(stepW - 1.5f, stepRiseHeight),
                                cornerRadius = CornerRadius(3f, 3f)
                            )

                            // Step top glowing edge
                            drawLine(
                                color = if (isStepLit) intColorFromHex(activeItem.col) else Color.White.copy(alpha = 0.15f),
                                start = Offset(stepX, stepY),
                                end = Offset(stepX + stepW - 1.5f, stepY),
                                strokeWidth = 1.5f
                            )
                        }

                        // 7. Draw Player Avatar (At interpolated position)
                        // Player progress is the global completion ratio
                        val overallProgress = (activeIndex.toFloat() / activeList.size) +
                                (activeCompletedCount.toFloat() / (activeItem.c * activeList.size))

                        val playerX = startX + (endX - startX) * overallProgress.coerceIn(0f, 1f)
                        val playerYInterpolatedHeight = (stairsMaxHeight * overallProgress).coerceIn(0f, stairsMaxHeight)
                        val playerY = groundY - playerYInterpolatedHeight - 18f + playerBounceTranslationY

                        // Glowing soul halo
                        drawCircle(
                            color = intColorFromHex(activeItem.col).copy(alpha = 0.3f),
                            radius = 16f,
                            center = Offset(playerX, playerY)
                        )

                        // Traditional traditional clothing outline (Traveler)
                        // Head
                        drawCircle(
                            color = Color(0xFFF4C97A),
                            radius = 6f,
                            center = Offset(playerX, playerY - 11f)
                        )
                        // Halo crescent crest above head
                        val crescentCrestPath = Path().apply {
                            moveTo(playerX - 6f, playerY - 21f)
                            quadraticTo(playerX, playerY - 25f, playerX + 6f, playerY - 21f)
                            quadraticTo(playerX, playerY - 22f, playerX - 6f, playerY - 21f)
                        }
                        drawPath(crescentCrestPath, color = GoldLight.copy(alpha = 0.8f))

                        // Body (traditional robe)
                        val robePath = Path().apply {
                            moveTo(playerX - 6f, playerY - 5f)
                            lineTo(playerX + 6f, playerY - 5f)
                            lineTo(playerX + 8f, playerY + 12f)
                            lineTo(playerX - 8f, playerY + 12f)
                            close()
                        }
                        drawPath(robePath, color = Color(0xFFD4E9D6))

                        // Golden Sash belt
                        drawLine(
                            color = intColorFromHex(activeItem.col),
                            start = Offset(playerX - 7f, playerY + 2f),
                            end = Offset(playerX + 7f, playerY + 2f),
                            strokeWidth = 2.5f
                        )
                    }

                    // Twinkling Floating word labels overlay container
                    Box(modifier = Modifier.fillMaxSize()) {
                        activeFloatingItems.forEach { item ->
                            val triggerWordAnimation = remember { Animatable(0f) }
                            LaunchedEffect(item.id) {
                                triggerWordAnimation.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(1200, easing = LinearOutSlowInEasing)
                                )
                                activeFloatingItems = activeFloatingItems.filter { it.id != item.id }
                            }

                            val animatedAlpha = 1f - triggerWordAnimation.value
                            val animatedOffsetY = -100f * triggerWordAnimation.value
                            val animatedScale = 1f + (0.4f * triggerWordAnimation.value)

                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .offset {
                                        IntOffset(
                                            x = -50,
                                            y = animatedOffsetY.toInt()
                                        )
                                    }
                                    .alpha(animatedAlpha)
                            ) {
                                Card(
                                    modifier = Modifier.border(
                                        1.dp,
                                        item.color.copy(alpha = 0.5f),
                                        RoundedCornerShape(8.dp)
                                    ),
                                    colors = CardDefaults.cardColors(containerColor = DarkDeepBg.copy(alpha = 0.85f)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = item.text,
                                        color = item.color,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        fontFamily = FontFamily.Serif
                                    )
                                }
                            }
                        }
                    }
                }

                // Remembrance Details Panel
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Title
                        Text(
                            text = activeItem.s,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = intColorFromHex(activeItem.col),
                            textAlign = TextAlign.Center,
                            fontFamily = FontFamily.Serif
                        )

                        HorizontalDivider(
                            color = GoldPrimary.copy(alpha = 0.15f),
                            modifier = Modifier.width(100.dp)
                        )

                        // Main Text Display (Scrollable or fully expanded)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize()
                                .heightIn(max = if (isDhikrExpanded) 500.dp else 120.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = activeItem.f,
                                fontSize = 18.sp,
                                lineHeight = 28.sp,
                                color = SoftText,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Serif,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Expand trigger button
                        TextButton(
                            onClick = {
                                isDhikrExpanded = !isDhikrExpanded
                                triggerVibration()
                            },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDhikrExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = "توسيع",
                                    tint = GoldLight
                                )
                                Text(
                                    text = if (isDhikrExpanded) "تصغير النص" else "عرض الذكر كاملاً",
                                    color = GoldLight,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Target prompt label
                        Box(
                            modifier = Modifier
                                .background(
                                    intColorFromHex(activeItem.col).copy(alpha = 0.12f),
                                    RoundedCornerShape(30.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (activeItem.c > 1) "يُكرر ${activeItem.c} مرات" else "مرة واحدة",
                                color = intColorFromHex(activeItem.col),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Source/Reference
                        if (activeItem.src.isNotEmpty()) {
                            Text(
                                text = "المصدر: ${activeItem.src}",
                                fontSize = 11.sp,
                                color = GrayText,
                                modifier = Modifier.alpha(0.7f)
                            )
                        }
                    }
                }

                // Master Buttons Controls Panel
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Next / Skip button
                    Button(
                        onClick = {
                            viewModel.skipToNextLevel()
                            triggerVibration()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1B2C24),
                            contentColor = IslamicGreenLight
                        ),
                        modifier = Modifier
                            .weight(0.35f)
                            .height(56.dp)
                            .testTag("skip_button_next"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, IslamicGreenLight.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "التالي ✦",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    // Main Zikr Tap button
                    Button(
                        onClick = {
                            viewModel.performDhikrTap()
                            triggerVibration()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = intColorFromHex(activeItem.col),
                            contentColor = DarkDeepBg
                        ),
                        modifier = Modifier
                            .weight(0.65f)
                            .height(56.dp)
                            .testTag("dhikr_tap_button_main"),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
                    ) {
                        Text(
                            text = "اذكر الله",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Spacer(modifier = Modifier.height(30.dp))
            }

            // Floating 📿 Misbaha badge button (Bottom-Right)
            FloatingActionButton(
                onClick = {
                    isMisbahaOpen = true
                    triggerVibration()
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("misbaha_fab"),
                containerColor = GoldPrimary,
                contentColor = DarkDeepBg,
                shape = CircleShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("📿", fontSize = 18.sp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "المسبحة",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 11.sp
                        )
                        Box(
                            modifier = Modifier
                                .background(DarkDeepBg.copy(alpha = 0.25f), CircleShape)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "$activeTasbihSessionCount",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = SoftText
                            )
                        }
                    }
                }
            }

            // Misbaha Bottom Drawer Page Sheet Component
            if (isMisbahaOpen) {
                Dialog(
                    onDismissRequest = { isMisbahaOpen = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                onClick = { isMisbahaOpen = false },
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            )
                            .background(Color.Black.copy(alpha = 0.6f))
                    ) {
                        // Drawing Page container
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .clickable(
                                    onClick = { },
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() }
                                )
                                .border(
                                    BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
                                    RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                                ),
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                            colors = CardDefaults.cardColors(containerColor = DarkDeepBg)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp, horizontal = 16.dp)
                                    .navigationBarsPadding(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Close and reset headers
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TextButton(
                                            onClick = {
                                                showCustomTasbihCreator = true
                                                triggerVibration()
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = GoldLight)
                                        ) {
                                            Text("✏️ تخصيص", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }

                                        TextButton(
                                            onClick = {
                                                viewModel.resetTasbihSession()
                                                triggerVibration()
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF8A80))
                                        ) {
                                            Text("↺ تصفير", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "📿 المسبحة الرقمية",
                                            fontWeight = FontWeight.ExtraBold,
                                            color = GoldLight,
                                            fontSize = 15.sp
                                        )
                                        IconButton(onClick = { isMisbahaOpen = false }) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "اغلاق",
                                                tint = SoftText
                                            )
                                        }
                                    }
                                }

                                // Active Tasbih item selection title
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = DarkCardBg),
                                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.15f))
                                ) {
                                    Text(
                                        text = activeTasbihText,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SoftText,
                                        textAlign = TextAlign.Center,
                                        fontFamily = FontFamily.Serif,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp)
                                    )
                                }

                                // Interactive Progress Ring + Session details Stats row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    // Left column Session Stats
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("الدورات المكتملة", color = GrayText, fontSize = 9.sp)
                                        Text(
                                            text = "${stats.completedTasbihSessions}",
                                            color = IslamicGreenLight,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Black
                                        )

                                        Spacer(modifier = Modifier.height(10.dp))

                                        Text("جملة التسبيح", color = GrayText, fontSize = 9.sp)
                                        Text(
                                            text = "${stats.totalTasbihCount}",
                                            color = GoldLight,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }

                                    // Centered Round Ring Progress Composable
                                    Box(
                                        modifier = Modifier.size(130.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val percentDone = if (activeTasbihTarget > 0) {
                                            (activeTasbihSessionCount.toFloat() / activeTasbihTarget).coerceIn(0f, 1f)
                                        } else {
                                            0f
                                        }

                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            // Back base ring
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.06f),
                                                radius = size.width / 2f - 10f,
                                                style = Stroke(width = 8.dp.toPx())
                                            )

                                            // Lit round progress arc shifting hues
                                            val hueShift = 42f + (percentDone * 20f)
                                            val strokeColor = if (activeTasbihTarget > 0 && activeTasbihSessionCount >= activeTasbihTarget) {
                                                IslamicGreenLight
                                            } else {
                                                Color(0xFFC9A84C)
                                            }

                                            withTransform({
                                                rotate(-90f)
                                            }) {
                                                drawArc(
                                                    color = strokeColor,
                                                    startAngle = 0f,
                                                    sweepAngle = percentDone * 360f,
                                                    useCenter = false,
                                                    size = Size(size.width - 20f, size.height - 20f),
                                                    topLeft = Offset(10f, 10f),
                                                    style = Stroke(width = 8.dp.toPx())
                                                )
                                            }
                                        }

                                        // Central text counts
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$activeTasbihSessionCount",
                                                fontSize = 32.sp,
                                                fontWeight = FontWeight.Black,
                                                color = GoldLight,
                                                modifier = Modifier.align(Alignment.CenterHorizontally)
                                            )
                                            Text(
                                                text = if (activeTasbihTarget > 0) "/ $activeTasbihTarget" else "∞",
                                                fontSize = 11.sp,
                                                color = GrayText
                                            )
                                        }
                                    }
                                }

                                // Quick presets targets row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    val targets = listOf(7, 33, 99, 100, 0)
                                    targets.forEach { target ->
                                        val isSelected = activeTasbihTarget == target
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    if (isSelected) GoldPrimary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f),
                                                    RoundedCornerShape(30.dp)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isSelected) GoldPrimary else Color.Transparent,
                                                    RoundedCornerShape(30.dp)
                                                )
                                                .clickable {
                                                    viewModel.setTasbihTarget(target)
                                                    triggerVibration()
                                                }
                                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = if (target == 0) "حر" else "$target",
                                                color = if (isSelected) GoldLight else SoftText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                // Standard custom list of preloaded dhikrs (Quick selection strip)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    customDhikrs.forEach { custom ->
                                        val isThisActive = activeTasbihText == custom.text
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    if (isThisActive) IslamicGreen.copy(alpha = 0.22f) else DarkCardBg,
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isThisActive) IslamicGreenLight else GoldPrimary.copy(alpha = 0.1f),
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .clickable {
                                                    viewModel.selectTasbihDhikr(custom.text, custom.target)
                                                    triggerVibration()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = "${custom.text} (${custom.target})",
                                                color = if (isThisActive) IslamicGreenLight else SoftText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Serif
                                            )
                                        }
                                    }
                                }

                                // Large wide Tap clicker button
                                val isDoneComplete = activeTasbihTarget > 0 && activeTasbihSessionCount >= activeTasbihTarget
                                Button(
                                    onClick = {
                                        viewModel.tapCustomTasbih()
                                        triggerVibration()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isDoneComplete) IslamicGreenLight else GoldPrimary,
                                        contentColor = DarkDeepBg
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                        .testTag("tasbih_tap_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                                ) {
                                    Text(
                                        text = if (isDoneComplete) "مكتملة! اضغط للبدء مجدداً" else "سبّح ✦ اضغط هنا",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                // Visual tracking counts progress dots row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "التقدم: ",
                                        fontSize = 11.sp,
                                        color = GrayText,
                                        modifier = Modifier.padding(end = 4.dp)
                                    )
                                    if (activeTasbihTarget > 0) {
                                        val dotsToShow = activeTasbihTarget.coerceAtMost(33)
                                        for (i in 0 until dotsToShow) {
                                            val lit = i < ((activeTasbihSessionCount.toFloat() / activeTasbihTarget) * dotsToShow)
                                            Box(
                                                modifier = Modifier
                                                    .padding(2.dp)
                                                    .size(6.dp)
                                                    .background(
                                                        if (lit) GoldPrimary else Color.White.copy(alpha = 0.08f),
                                                        CircleShape
                                                    )
                                            )
                                        }
                                    } else {
                                        Text(text = "وضع حر دون حدود", fontSize = 11.sp, color = GoldLight)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Custom dynamic Tasbih item creator dialogue Modal
            if (showCustomTasbihCreator) {
                var newDhikrText by remember { mutableStateOf("") }
                var newDhikrTarget by remember { mutableStateOf("33") }

                Dialog(onDismissRequest = { showCustomTasbihCreator = false }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .border(BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)), RoundedCornerShape(20.dp)),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkDeepBg)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "✏️ تخصيص ذكر جديد",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = GoldLight,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )

                            OutlinedTextField(
                                value = newDhikrText,
                                onValueChange = { newDhikrText = it },
                                label = { Text("نص الذكر") },
                                textStyle = TextStyle(color = SoftText, fontSize = 16.sp, fontFamily = FontFamily.Serif),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = TextFieldDefaults.colors(
                                    unfocusedContainerColor = DarkCardBg,
                                    focusedContainerColor = DarkCardBg,
                                    unfocusedLabelColor = GrayText,
                                    focusedLabelColor = GoldPrimary,
                                    focusedTextColor = SoftText,
                                    unfocusedTextColor = SoftText
                                )
                            )

                            OutlinedTextField(
                                value = newDhikrTarget,
                                onValueChange = { newDhikrTarget = it.filter { ch -> ch.isDigit() } },
                                label = { Text("العدد المستهدف (0 للحر)") },
                                textStyle = TextStyle(color = SoftText, fontSize = 16.sp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = TextFieldDefaults.colors(
                                    unfocusedContainerColor = DarkCardBg,
                                    focusedContainerColor = DarkCardBg,
                                    unfocusedLabelColor = GrayText,
                                    focusedLabelColor = GoldPrimary,
                                    focusedTextColor = SoftText,
                                    unfocusedTextColor = SoftText
                                )
                            )

                            // Quick suggestion chips
                            val templates = listOf("سبحان الله وبحمده", "لا إله إلا الله", "أستغفر الله", "الصلاة على النبي")
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                maxItemsInEachRow = 3
                            ) {
                                templates.forEach { text ->
                                    Box(
                                        modifier = Modifier
                                            .padding(vertical = 4.dp)
                                            .background(DarkCardBg, RoundedCornerShape(8.dp))
                                            .clickable {
                                                newDhikrText = text
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(text = text, color = SoftText, fontSize = 10.sp, fontFamily = FontFamily.Serif)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TextButton(
                                    onClick = { showCustomTasbihCreator = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("إلغاء", color = Color.LightGray)
                                }

                                Button(
                                    onClick = {
                                        if (newDhikrText.isNotBlank()) {
                                            val limit = newDhikrTarget.toIntOrNull() ?: 33
                                            viewModel.addCustomTasbihDhikr(newDhikrText, limit)
                                            viewModel.selectTasbihDhikr(newDhikrText, limit)
                                            showCustomTasbihCreator = false
                                            triggerVibration()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = DarkDeepBg),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("حفظ وعمل", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Reward Benefit alert modal Dialog
            showReward?.let { item ->
                Dialog(
                    onDismissRequest = { viewModel.dismissRewardDialog() }
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .border(BorderStroke(2.dp, GoldPrimary), RoundedCornerShape(24.dp)),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkDeepBg)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(text = "🌟", fontSize = 48.sp)
                            Text(
                                text = "أجرك عند الله عظبم",
                                color = GoldLight,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            HorizontalDivider(color = GoldPrimary.copy(alpha = 0.2f))

                            Text(
                                text = item.r,
                                color = SoftText,
                                fontSize = 16.sp,
                                lineHeight = 24.sp,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Serif
                            )

                            if (item.src.isNotEmpty()) {
                                Text(
                                    text = item.src,
                                    color = GrayText,
                                    fontSize = 12.sp,
                                    modifier = Modifier.alpha(0.7f)
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.dismissRewardDialog()
                                    triggerVibration()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = DarkDeepBg),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            ) {
                                Text("الحمد لله", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            // High Celebration Paradise Completed Screen Overlay Dialog
            if (showUniverseCompleted) {
                Dialog(
                    onDismissRequest = { },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFFFFFDF5),
                                        Color(0xFFFFF8E1),
                                        Color(0xFFF0FFF4),
                                        Color(0xFFE8F5FF)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        // Falling paradise elements particles simulator canvas
                        val infiniteOffset = rememberInfiniteTransition(label = "petals")
                        val petalsFallValue by infiniteOffset.animateFloat(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(4000, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "petals_fall"
                        )

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            // Draw 40 rose symbols or glowing green particles falling gently
                            for (i in 0 until 40) {
                                val fallX = (w / 40) * i + (sin(petalsFallValue * 2 * PI + i) * 30f).toFloat()
                                val fallY = (h * ((petalsFallValue + (i.toFloat() / 40)) % 1f))
                                drawCircle(
                                    color = listOf(
                                        Color(0xFFFFD700),
                                        Color(0xFFC9A84C),
                                        Color(0xFF52B788),
                                        Color(0xFF81C784)
                                    )[i % 4],
                                    radius = 3.5f + (i % 3),
                                    center = Offset(fallX, fallY),
                                    alpha = 0.7f
                                )
                            }
                        }

                        // Core dialogue message box
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "🕌",
                                fontSize = 90.sp,
                                modifier = Modifier.animateContentSize()
                            )

                            Text(
                                text = "الجنة درجات",
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFB8860B),
                                textAlign = TextAlign.Center,
                                fontFamily = FontFamily.Serif
                            )

                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0x22C9A84C)),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "وَلَذِكْرُ اللَّهِ أَكْبَرُ",
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2D6A4F),
                                        fontFamily = FontFamily.Serif
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "وأسأل الله لك الفردوس الأعلى من الجنة",
                                        fontSize = 16.sp,
                                        color = Color(0xFF4A3800),
                                        textAlign = TextAlign.Center,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = "حفظك الله ورعاك وأدام عليك نعمة الذكر والاستغفار المبارك.",
                                fontSize = 14.sp,
                                color = Color.DarkGray,
                                textAlign = TextAlign.Center,
                                fontFamily = FontFamily.Serif
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Button(
                                onClick = {
                                    viewModel.restartJourney()
                                    triggerVibration()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = DarkDeepBg
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                            ) {
                                Text(
                                    text = "الرحلة مجدداً 🌟",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Helper states hold animated items
data class FloatingItemState(
    val id: Long,
    val text: String,
    val color: Color
)

@Composable
fun animatedCountBumpTrigger(count: Int): Boolean {
    var trigger by remember { mutableStateOf(false) }
    LaunchedEffect(count) {
        if (count > 0) {
            trigger = true
            delay(150)
            trigger = false
        }
    }
    return trigger
}

// Convert Hex string safely
fun intColorFromHex(hex: String, default: Color = Color(0xFFC9A84C)): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        default
    }
}
