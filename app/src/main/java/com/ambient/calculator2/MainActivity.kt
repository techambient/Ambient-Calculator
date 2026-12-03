package com.ambient.calculator2

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.res.Configuration
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ambient.calculator2.ui.theme.CalculatorTheme
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CalculatorTheme {
                CalculatorApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorApp(viewModel: CalculatorViewModel = viewModel()) {
    val colorScheme = MaterialTheme.colorScheme
    var showHistoryOverlay by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    
    val isAmoled = viewModel.isAmoledMode
    val context = LocalContext.current

    LaunchedEffect(viewModel.isKeepAwakeEnabled) {
        val window = (context as? android.app.Activity)?.window
        if (viewModel.isKeepAwakeEnabled) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(viewModel.isIncognitoMode) {
        val window = (context as? android.app.Activity)?.window
        if (viewModel.isIncognitoMode) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.checkForUpdates(context)
    }

    viewModel.updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdateDialog() },
            shape = RoundedCornerShape(32.dp),
            containerColor = if (isAmoled) Color.Black else colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    "Update Available (Version 4.0 > Version ${info.latestVersion})",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isAmoled) Color.White else colorScheme.onSurface
                )
            },
            text = {
                Text(
                    info.changelog.ifEmpty { "New version available with improvements." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isAmoled) Color.White.copy(alpha = 0.85f) else colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/techambient/Ambient-Calculator/releases/latest"))
                            context.startActivity(intent)
                        } catch (e: Exception) { }
                        viewModel.dismissUpdateDialog()
                    }
                ) {
                    Text("Update Now", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                    Text("Dismiss", style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            shape = RoundedCornerShape(32.dp),
            containerColor = if (isAmoled) Color.Black else colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isAmoled) Color.White else colorScheme.onSurface
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    SettingItemRow(
                        title = "Business mode",
                        subtitle = "Treat A + B% as A + (A * B / 100)",
                        checked = viewModel.isBusinessMode,
                        isAmoled = isAmoled,
                        onCheckedChange = { viewModel.onAction(CalculatorAction.ToggleBusinessMode) }
                    )
                    SettingItemRow(
                        title = "AMOLED Mode",
                        subtitle = "Pure black theme with white text",
                        checked = viewModel.isAmoledMode,
                        isAmoled = isAmoled,
                        onCheckedChange = { viewModel.onAction(CalculatorAction.ToggleAmoledMode) }
                    )
                    SettingItemRow(
                        title = "Incognito Mode",
                        subtitle = "Stop saving calculation history",
                        checked = viewModel.isIncognitoMode,
                        isAmoled = isAmoled,
                        onCheckedChange = { viewModel.onAction(CalculatorAction.ToggleIncognitoMode) }
                    )
                    SettingItemRow(
                        title = "Haptic Feedback",
                        subtitle = "Vibrate when pressing buttons",
                        checked = viewModel.isHapticEnabled,
                        isAmoled = isAmoled,
                        onCheckedChange = { viewModel.onAction(CalculatorAction.ToggleHaptic) }
                    )
                    SettingItemRow(
                        title = "Auto Copy Results",
                        subtitle = "Automatically copy to clipboard on '='",
                        checked = viewModel.isAutoCopyEnabled,
                        isAmoled = isAmoled,
                        onCheckedChange = { viewModel.onAction(CalculatorAction.ToggleAutoCopy) }
                    )
                    SettingItemRow(
                        title = "Keep Device Awake",
                        subtitle = "Prevent screen from turning off",
                        checked = viewModel.isKeepAwakeEnabled,
                        isAmoled = isAmoled,
                        onCheckedChange = { viewModel.onAction(CalculatorAction.ToggleKeepAwake) }
                    )
                    SettingItemRow(
                        title = "Gradient Background",
                        subtitle = "Enable soft Material gradient background",
                        checked = viewModel.isGradientBackgroundEnabled,
                        isAmoled = isAmoled,
                        onCheckedChange = { viewModel.onAction(CalculatorAction.ToggleGradientBackground) }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = if (isAmoled) Color.White.copy(alpha = 0.2f) else colorScheme.outlineVariant
                    )
                    TextButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/techambient/Ambient-Calculator/blob/main/LICENSE"))
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Open Source License",
                            textAlign = TextAlign.Start,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isAmoled) Color.White else colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettings = false }) {
                    Text("Close", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        )
    }

    val isDark = isSystemInDarkTheme()
    val isGradientEnabled = viewModel.isGradientBackgroundEnabled
    val backgroundModifier = remember(colorScheme, isAmoled, isGradientEnabled, isDark) {
        if (isAmoled) {
            Modifier.background(Color.Black)
        } else if (!isGradientEnabled) {
            Modifier.background(colorScheme.background)
        } else {
            val startColor = colorScheme.surfaceContainerLow
            val midColor1 = colorScheme.secondaryContainer.copy(alpha = if (isDark) 0.35f else 0.50f)
            val midColor2 = colorScheme.primaryContainer.copy(alpha = if (isDark) 0.30f else 0.45f)
            val endColor = colorScheme.tertiaryContainer.copy(alpha = if (isDark) 0.20f else 0.35f)
            
            val brush = Brush.linearGradient(
                colors = listOf(startColor, midColor1, midColor2, endColor),
                start = Offset(0f, 0f),
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
            Modifier.background(brush)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(backgroundModifier)
    ) {
        BoxWithConstraints {
            val width = maxWidth
            val height = maxHeight
            val isWideLayout = width >= 840.dp
            val isPhoneLandscape = height < 500.dp && width > height

            Box(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWideLayout) {
                        Surface(
                            modifier = Modifier.width(320.dp).fillMaxHeight().padding(16.dp),
                            shape = RoundedCornerShape(32.dp),
                            color = if (isAmoled) Color.Black else colorScheme.surfaceContainerLow,
                            tonalElevation = if (isAmoled) 0.dp else 2.dp,
                            border = if (isAmoled) BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)) else null
                        ) {
                            HistorySection(history = viewModel.history, onAction = viewModel::onAction, isAmoledMode = isAmoled, modifier = Modifier.padding(20.dp))
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        topBar = {
                            CenterAlignedTopAppBar(
                                title = {
                                    if (!isWideLayout) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                "Calculator",
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                color = if (isAmoled) Color.White else colorScheme.onSurface
                                            )
                                            if (viewModel.isIncognitoMode) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isAmoled) Color.White.copy(alpha = 0.2f) else colorScheme.tertiaryContainer,
                                                    modifier = Modifier.padding(start = 4.dp)
                                                ) {
                                                    Text(
                                                        "Incognito",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                        color = if (isAmoled) Color.White else colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(onClick = { viewModel.onAction(CalculatorAction.ToggleIncognitoMode) }) {
                                        Icon(
                                            if (viewModel.isIncognitoMode) painterResource(R.drawable.ic_visibility_off) else painterResource(R.drawable.ic_visibility),
                                            contentDescription = "Incognito",
                                            tint = if (isAmoled) Color.White else colorScheme.onSurface
                                        )
                                    }
                                    IconButton(onClick = { showSettings = true }) {
                                        Icon(painterResource(R.drawable.ic_settings), contentDescription = "Settings", tint = if (isAmoled) Color.White else colorScheme.onSurface)
                                    }
                                    if (!isWideLayout) {
                                        IconButton(onClick = { showHistoryOverlay = !showHistoryOverlay }) {
                                            Icon(
                                                if (showHistoryOverlay) painterResource(R.drawable.ic_more_vert) else painterResource(R.drawable.ic_history),
                                                contentDescription = "History",
                                                tint = if (isAmoled) Color.White else colorScheme.onSurface
                                            )
                                        }
                                    }
                                },
                                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
                            )
                        },
                        containerColor = Color.Transparent
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                            if (isPhoneLandscape) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        shape = RoundedCornerShape(32.dp),
                                        color = if (isAmoled) Color.Black else colorScheme.surfaceContainerHigh,
                                        tonalElevation = if (isAmoled) 0.dp else 4.dp,
                                        border = if (isAmoled) BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)) else null
                                    ) {
                                        DisplaySection(viewModel = viewModel, expression = viewModel.display, result = viewModel.result, livePreview = viewModel.livePreview, isAmoledMode = isAmoled, modifier = Modifier.padding(20.dp))
                                    }
                                    Box(modifier = Modifier.weight(1.5f)) {
                                        ButtonsGrid(viewModel = viewModel, isAdvanced = viewModel.isAdvancedMode)
                                    }
                                }
                            } else {
                                CalculatorScreen(viewModel = viewModel)
                            }
                        }
                    }
                }


                AnimatedVisibility(
                    visible = showHistoryOverlay && !isWideLayout,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(animationSpec = tween(300)),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(animationSpec = tween(300))
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = if (isAmoled) Color.Black else colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
                        tonalElevation = 8.dp,
                        border = if (isAmoled) BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)) else null
                    ) {
                        HistorySection(
                            history = viewModel.history,
                            onAction = viewModel::onAction,
                            onClose = { showHistoryOverlay = false },
                            isAmoledMode = isAmoled,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingItemRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    isAmoled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (isAmoled) Color.White else colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isAmoled) Color.White.copy(alpha = 0.7f) else colorScheme.outline
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = if (isAmoled) SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color.White,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.DarkGray
            ) else SwitchDefaults.colors()
        )
    }
}

@Composable
fun CalculatorScreen(viewModel: CalculatorViewModel, modifier: Modifier = Modifier) {
    val isAmoled = viewModel.isAmoledMode
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.weight(1.2f).fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = if (isAmoled) Color.Black else colorScheme.surfaceContainerHigh,
            tonalElevation = if (isAmoled) 0.dp else 4.dp,
            border = if (isAmoled) BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)) else null
        ) {
            DisplaySection(
                viewModel = viewModel,
                expression = viewModel.display,
                result = viewModel.result,
                livePreview = viewModel.livePreview,
                isAmoledMode = isAmoled,
                modifier = Modifier.fillMaxSize().padding(24.dp)
            )
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = if (isAmoled) Color.Black else colorScheme.surfaceContainerHighest,
                border = if (isAmoled) BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)) else null,
                modifier = Modifier.animateContentSize(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExpressiveSegmentButton(
                        text = "Basic",
                        isSelected = !viewModel.isAdvancedMode,
                        isAmoled = isAmoled,
                        onClick = { if (viewModel.isAdvancedMode) viewModel.onAction(CalculatorAction.ToggleMode) }
                    )
                    ExpressiveSegmentButton(
                        text = "Advanced",
                        isSelected = viewModel.isAdvancedMode,
                        isAmoled = isAmoled,
                        onClick = { if (!viewModel.isAdvancedMode) viewModel.onAction(CalculatorAction.ToggleMode) }
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.weight(3f),
            color = Color.Transparent
        ) {
            ButtonsGrid(viewModel = viewModel, isAdvanced = viewModel.isAdvancedMode)
        }
    }
}

@Composable
fun ExpressiveSegmentButton(
    text: String,
    isSelected: Boolean,
    isAmoled: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val backgroundColor by animateColorAsState(
        targetValue = when {
            isSelected && isAmoled -> Color.White
            isSelected -> colorScheme.primary
            else -> Color.Transparent
        },
        animationSpec = tween(250),
        label = "segmentBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isSelected && isAmoled -> Color.Black
            isSelected -> colorScheme.onPrimary
            isAmoled -> Color.White
            else -> colorScheme.onSurfaceVariant
        },
        animationSpec = tween(250),
        label = "segmentContent"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = backgroundColor,
        modifier = Modifier.clip(CircleShape)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun DisplaySection(
    viewModel: CalculatorViewModel,
    expression: String,
    result: String,
    livePreview: String = "",
    isAmoledMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val hasError = result == "Error" || viewModel.errorMessage.isNotEmpty()
    val isCalculated = result.isNotEmpty() && !hasError
    val context = LocalContext.current
    var totalDragAmount by remember { mutableFloatStateOf(0f) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val triggerVibration = remember(viewModel.isHapticEnabled, context) {
        {
            try {
                if (viewModel.isHapticEnabled) {
                    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                        vibratorManager?.defaultVibrator
                    } else {
                        @Suppress("DEPRECATION")
                        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    }
                    vibrator?.let {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            it.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            it.vibrate(50)
                        }
                    }
                }
            } catch (e: Exception) { }
        }
    }

    BoxWithConstraints(
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = {
                    totalDragAmount = 0f
                },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    totalDragAmount += dragAmount
                },
                onDragEnd = {
                    val threshold = 40.dp.toPx()
                    if (totalDragAmount > threshold) {
                        // Swipe Left -> Right = Undo
                        triggerVibration()
                        viewModel.onAction(CalculatorAction.Undo)
                    } else if (totalDragAmount < -threshold) {
                        // Swipe Right -> Left = Redo
                        triggerVibration()
                        viewModel.onAction(CalculatorAction.Redo)
                    }
                    totalDragAmount = 0f
                }
            )
        }
    ) {
        val parentHeight = maxHeight.value

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.End
        ) {
            AnimatedVisibility(
                visible = !isCalculated,
                enter = fadeIn(animationSpec = tween(200)) + expandVertically(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(150)) + shrinkVertically(animationSpec = tween(150))
            ) {
                Column {
                    AnimatedContent(
                        targetState = expression.ifEmpty { "0" },
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(200)) + slideInVertically(animationSpec = tween(200)))
                                .togetherWith(fadeOut(animationSpec = tween(150)) + slideOutVertically(animationSpec = tween(150)))
                        },
                        label = "expression"
                    ) { targetText ->
                        val baseExprSize = (parentHeight * 0.18f).coerceIn(14f, 28f)
                        val exprLengthFactor = when {
                            targetText.length > 25 -> 0.55f
                            targetText.length > 15 -> 0.75f
                            else -> 1.0f
                        }
                        val fontSize = (baseExprSize * exprLengthFactor).sp
                        val safeCursorPos = viewModel.cursorPosition.coerceIn(0, targetText.length)

                        val annotatedExpression = remember(targetText, safeCursorPos, isCalculated) {
                            buildAnnotatedString {
                                if (targetText != "0" && targetText.isNotEmpty()) {
                                    append(targetText.substring(0, safeCursorPos))
                                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = if (isAmoledMode) Color.White else colorScheme.primary)) {
                                        append("|")
                                    }
                                    append(targetText.substring(safeCursorPos))
                                } else {
                                    append(targetText)
                                }
                            }
                        }

                        Text(
                            text = annotatedExpression,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = fontSize, fontWeight = FontWeight.Medium),
                            color = if (isAmoledMode) Color.White.copy(alpha = 0.85f) else colorScheme.secondary,
                            maxLines = 2,
                            textAlign = TextAlign.End,
                            onTextLayout = { layoutResult -> textLayoutResult = layoutResult },
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(targetText) {
                                    detectTapGestures { tapOffset ->
                                        textLayoutResult?.let { layout ->
                                            val offset = layout.getOffsetForPosition(tapOffset)
                                            val clampedOffset = offset.coerceIn(0, targetText.length)
                                            viewModel.onAction(CalculatorAction.MoveCursor(clampedOffset))
                                        }
                                    }
                                }
                        )
                    }
                    Spacer(modifier = Modifier.height((parentHeight * 0.04f).coerceIn(4f, 12f).dp))
                }
            }

            if (hasError && viewModel.errorMessage.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isAmoledMode) Color.Red.copy(alpha = 0.25f) else colorScheme.errorContainer,
                    border = if (isAmoledMode) BorderStroke(1.dp, Color.Red) else null,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = "⚠️ ${viewModel.errorMessage}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isAmoledMode) Color(0xFFFFB4AB) else colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            } else {
                val targetResultText = if (isCalculated) result else livePreview
                AnimatedContent(
                    targetState = targetResultText,
                    transitionSpec = {
                        (scaleIn(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) + fadeIn())
                            .togetherWith(scaleOut(animationSpec = tween(150)) + fadeOut())
                    },
                    label = "result"
                ) { targetResult ->
                    val fontSize = if (isCalculated) {
                        val baseResultSize = (parentHeight * 0.42f).coerceIn(28f, 96f)
                        val lengthFactor = when {
                            targetResult.length > 15 -> 0.42f
                            targetResult.length > 12 -> 0.55f
                            targetResult.length > 10 -> 0.68f
                            targetResult.length > 8 -> 0.82f
                            else -> 1.0f
                        }
                        (baseResultSize * lengthFactor).sp
                    } else {
                        val basePreviewSize = (parentHeight * 0.18f).coerceIn(14f, 28f)
                        val previewLengthFactor = when {
                            targetResult.length > 20 -> 0.60f
                            targetResult.length > 15 -> 0.75f
                            else -> 1.0f
                        }
                        (basePreviewSize * previewLengthFactor).sp
                    }

                    Text(
                        text = targetResult,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = if (isCalculated) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = fontSize
                        ),
                        color = if (isAmoledMode) Color.White else if (isCalculated) colorScheme.primary else colorScheme.outline,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun HistorySection(
    history: List<HistoryItem>,
    onAction: (CalculatorAction) -> Unit,
    isAmoledMode: Boolean = false,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "History",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isAmoledMode) Color.White else colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (history.isNotEmpty()) {
                    TextButton(onClick = { onAction(CalculatorAction.ClearHistory) }) {
                        Text(
                            "Clear",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isAmoledMode) Color.White else colorScheme.primary
                        )
                    }
                }
                if (onClose != null) {
                    IconButton(onClick = onClose) {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = "Close",
                            tint = if (isAmoledMode) Color.White else colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (history.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No calculation history yet",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isAmoledMode) Color.White.copy(alpha = 0.5f) else colorScheme.outline
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val grouped = history.groupBy { SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault()).format(Date(it.timestamp)) }
                grouped.forEach { (date, items) ->
                    item {
                        Text(
                            text = date,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isAmoledMode) Color.White.copy(alpha = 0.7f) else colorScheme.primary,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(items, key = { it.timestamp.toString() + it.expression }) { item ->
                        val context = LocalContext.current
                        HistoryItemRow(
                            item = item,
                            isAmoledMode = isAmoledMode,
                            onSelect = {
                                onAction(CalculatorAction.SelectHistory(item))
                                onClose?.invoke()
                            },
                            onDelete = {
                                onAction(CalculatorAction.DeleteHistoryItem(item))
                            },
                            onShare = {
                                try {
                                    val shareText = "${item.expression} = ${item.result}"
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Calculation"))
                                } catch (e: Exception) { }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryItemRow(
    item: HistoryItem,
    isAmoledMode: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var offsetX by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = offsetX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "historySwipe"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .pointerInput(item) {
                detectHorizontalDragGestures(
                    onDragStart = { offsetX = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        offsetX += dragAmount
                    },
                    onDragEnd = {
                        val threshold = 75.dp.toPx()
                        if (offsetX > threshold) {
                            // Left to Right -> Share
                            onShare()
                        } else if (offsetX < -threshold) {
                            // Right to Left -> Delete
                            onDelete()
                        }
                        offsetX = 0f
                    }
                )
            }
    ) {
        // Background Indicators
        Row(
            modifier = Modifier
                .matchParentSize()
                .background(
                    when {
                        offsetX > 20f -> if (isAmoledMode) Color.White.copy(alpha = 0.2f) else colorScheme.primaryContainer
                        offsetX < -20f -> if (isAmoledMode) Color.Red.copy(alpha = 0.3f) else colorScheme.errorContainer
                        else -> Color.Transparent
                    },
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(horizontal = 20.dp),
            horizontalArrangement = if (offsetX > 0) Arrangement.Start else Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (offsetX > 20f) {
                Text(
                    "Share",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isAmoledMode) Color.White else colorScheme.onPrimaryContainer
                )
            } else if (offsetX < -20f) {
                Text(
                    "Delete",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isAmoledMode) Color(0xFFFFB4AB) else colorScheme.onErrorContainer
                )
            }
        }

        // Foreground History Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isAmoledMode) Color.Black else colorScheme.surfaceContainerHigh,
            border = if (isAmoledMode) BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)) else null,
            onClick = onSelect,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = animatedOffsetX }
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = item.expression,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isAmoledMode) Color.White.copy(alpha = 0.8f) else colorScheme.onSurfaceVariant
                )
                Text(
                    text = item.result,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (isAmoledMode) Color.White else colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun ButtonsGrid(viewModel: CalculatorViewModel, isAdvanced: Boolean) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isAmoled = viewModel.isAmoledMode
    val colorScheme = MaterialTheme.colorScheme

    val triggerVibration = remember(viewModel.isHapticEnabled, context) {
        {
            try {
                if (viewModel.isHapticEnabled) {
                    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                        vibratorManager?.defaultVibrator
                    } else {
                        @Suppress("DEPRECATION")
                        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    }
                    vibrator?.let {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            it.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            it.vibrate(50)
                        }
                    }
                }
            } catch (e: Exception) { }
        }
    }

    val copyToClipboard = remember(viewModel.isAutoCopyEnabled, context) {
        { text: String ->
            try {
                if (viewModel.isAutoCopyEnabled && text.isNotEmpty() && text != "Error") {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.let {
                        val clip = ClipData.newPlainText("Calculation Result", text)
                        it.setPrimaryClip(clip)
                    }
                }
            } catch (e: Exception) { }
        }
    }

    val standardButtons = @Composable {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CalcButton("AC", Modifier.weight(1f), colorScheme.errorContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Clear) }
                CalcButton("+/-", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Sign) }
                CalcButton("%", Modifier.weight(1f), colorScheme.tertiaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator("%")) }
                CalcButton("÷", Modifier.weight(1f), colorScheme.primaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator("/")) }
            }
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CalcButton("7", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(7)) }
                CalcButton("8", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(8)) }
                CalcButton("9", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(9)) }
                CalcButton("×", Modifier.weight(1f), colorScheme.primaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator("*")) }
            }
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CalcButton("4", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(4)) }
                CalcButton("5", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(5)) }
                CalcButton("6", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(6)) }
                CalcButton("-", Modifier.weight(1f), colorScheme.primaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator("-")) }
            }
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CalcButton("1", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(1)) }
                CalcButton("2", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(2)) }
                CalcButton("3", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(3)) }
                CalcButton("+", Modifier.weight(1f), colorScheme.primaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator("+")) }
            }
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CalcButton(".", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Decimal) }
                CalcButton("0", Modifier.weight(1f), isAmoledMode = isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Number(0)) }
                CalcButton("⌫", Modifier.weight(1f), colorScheme.tertiaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Backspace) }
                CalcButton("=", Modifier.weight(1f), colorScheme.primary, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Calculate); copyToClipboard(viewModel.result) }
            }
        }
    }

    if (isLandscape) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = isAdvanced,
                enter = expandHorizontally(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                    expandFrom = Alignment.Start
                ) + fadeIn(animationSpec = tween(250)) + slideInHorizontally(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                    initialOffsetX = { -it / 2 }
                ),
                exit = shrinkHorizontally(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                    shrinkTowards = Alignment.Start
                ) + fadeOut(animationSpec = tween(200)) + slideOutHorizontally(
                    animationSpec = tween(200),
                    targetOffsetX = { -it / 2 }
                ),
                modifier = Modifier.weight(0.75f).fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CalcButton("sin", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("sin")) }
                        CalcButton("cos", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("cos")) }
                        CalcButton("tan", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("tan")) }
                    }
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CalcButton("π", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Constant("π")) }
                        CalcButton("log", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("log")) }
                        CalcButton("ln", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("ln")) }
                    }
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CalcButton("(", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator("(")) }
                        CalcButton(")", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator(")")) }
                        CalcButton("^", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator("^")) }
                    }
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CalcButton("√", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("sqrt")) }
                        CalcButton("e", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Constant("e")) }
                        CalcButton("inv", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration() }
                    }
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                standardButtons()
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = isAdvanced,
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                    expandFrom = Alignment.Top
                ) + fadeIn(animationSpec = tween(250)) + slideInVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
                    initialOffsetY = { -it / 2 }
                ),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                    shrinkTowards = Alignment.Top
                ) + fadeOut(animationSpec = tween(200)) + slideOutVertically(
                    animationSpec = tween(200),
                    targetOffsetY = { -it / 2 }
                ),
                modifier = Modifier.weight(3f).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CalcButton("sin", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("sin")) }
                        CalcButton("cos", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("cos")) }
                        CalcButton("tan", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("tan")) }
                        CalcButton("π", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Constant("π")) }
                    }
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CalcButton("log", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("log")) }
                        CalcButton("ln", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("ln")) }
                        CalcButton("(", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator("(")) }
                        CalcButton(")", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator(")")) }
                    }
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CalcButton("^", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Operator("^")) }
                        CalcButton("√", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Function("sqrt")) }
                        CalcButton("e", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration(); viewModel.onAction(CalculatorAction.Constant("e")) }
                        CalcButton("inv", Modifier.weight(1f), colorScheme.secondaryContainer, isAmoled) { triggerVibration() }
                    }
                }
            }
            Box(modifier = Modifier.weight(5f)) {
                standardButtons()
            }
        }
    }
}

@Composable
fun CalcButton(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    isAmoledMode: Boolean = false,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "scale"
    )

    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) 18.dp else 28.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "cornerRadius"
    )

    val colorScheme = MaterialTheme.colorScheme
    val contentColor = remember(containerColor, colorScheme, isAmoledMode) {
        if (isAmoledMode) Color.White
        else when (containerColor) {
            colorScheme.primary -> colorScheme.onPrimary
            colorScheme.primaryContainer -> colorScheme.onPrimaryContainer
            colorScheme.secondaryContainer -> colorScheme.onSecondaryContainer
            colorScheme.tertiaryContainer -> colorScheme.onTertiaryContainer
            colorScheme.errorContainer -> colorScheme.onErrorContainer
            else -> colorScheme.onSurface
        }
    }

    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .fillMaxHeight()
            .clip(shape)
            .background(if (isAmoledMode) Color.Black else containerColor)
            .then(
                if (isAmoledMode) Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), shape)
                else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (text.length > 2) 18.sp else 26.sp
            ),
            color = contentColor
        )
    }
}

@Preview(showBackground = true)
@Composable
fun CalculatorPreview() {
    CalculatorTheme { CalculatorApp() }
}
