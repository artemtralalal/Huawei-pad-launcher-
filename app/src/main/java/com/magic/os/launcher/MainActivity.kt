package com.magic.os.launcher

import android.app.WallpaperManager
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magic.os.launcher.data.AppEntry
import com.magic.os.launcher.data.AppRepository
import com.magic.os.launcher.data.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        val repo = AppRepository(this)
        setContent {
            MaterialTheme(colorScheme = androidx.compose.material3.lightColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    LauncherRoot(prefs = prefs, repo = repo)
                }
            }
        }
    }
}

private enum class RootStage { ONBOARDING, DESKTOP }
private enum class OnboardStep { WELCOME, SCALE, READY, PICK_APPS }

@Composable
private fun LauncherRoot(prefs: Prefs, repo: AppRepository) {
    val context = LocalContext.current
    var stage by remember { mutableStateOf(if (prefs.onboardingDone) RootStage.DESKTOP else RootStage.ONBOARDING) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var wallpaperUri by remember { mutableStateOf(prefs.wallpaperUri) }
    var displayScale by remember { mutableFloatStateOf(prefs.displayScale.coerceIn(0.75f, 1.1f)) }

    LaunchedEffect(Unit) {
        apps = repo.loadApps()
    }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            prefs.wallpaperUri = uri.toString()
            wallpaperUri = uri.toString()
        }
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, displayScale) {
        Density(density = baseDensity.density * displayScale, fontScale = baseDensity.fontScale)
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackground(wallpaperUri = wallpaperUri)

            when (stage) {
                RootStage.ONBOARDING -> OnboardingFlow(
                    prefs = prefs,
                    apps = apps,
                    onScaleApplied = { displayScale = it.coerceIn(0.75f, 1.1f) },
                    onPickWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) },
                    onFinished = { stage = RootStage.DESKTOP }
                )
                RootStage.DESKTOP -> DesktopScreen(
                    prefs = prefs,
                    apps = apps,
                    wallpaperUri = wallpaperUri,
                    onPickWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) }
                )
            }
        }
    }
}

@Composable
private fun WallpaperBackground(wallpaperUri: String?) {
    val context = LocalContext.current
    if (wallpaperUri != null) {
        val bmp = remember(wallpaperUri) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(wallpaperUri)).use { input ->
                    input?.let { android.graphics.BitmapFactory.decodeStream(it) }
                }
            }.getOrNull()
        }
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmapCompose(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            return
        }
    }
    // Fallback: system wallpaper or gradient
    val sys = remember {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            val d = wm.drawable
            (d as? BitmapDrawable)?.bitmap
        }.getOrNull()
    }
    if (sys != null) {
        Image(bitmap = sys.asImageBitmapCompose(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFF7F7FB), Color(0xFFD9C8FF), Color(0xFFFFC7E5)))))
    }
}

private fun android.graphics.Bitmap.asImageBitmapCompose() = this.asImageBitmap()

@Composable
private fun OnboardingFlow(
    prefs: Prefs,
    apps: List<AppEntry>,
    onScaleApplied: (Float) -> Unit,
    onPickWallpaper: () -> Unit,
    onFinished: () -> Unit
) {
    var step by remember { mutableStateOf(OnboardStep.WELCOME) }
    var scale by remember { mutableFloatStateOf(prefs.displayScale.coerceIn(0.75f, 1.1f)) }
    var refresh by remember { mutableIntStateOf(prefs.refreshRate) }

    Box(Modifier.fillMaxSize()) {
        when (step) {
            OnboardStep.WELCOME -> WelcomeOnboarding(onContinue = { step = OnboardStep.SCALE })
            OnboardStep.SCALE -> ScaleSetupScreen(
                initialScale = scale,
                initialRefresh = refresh,
                onScaleChange = { scale = it; prefs.displayScale = it; onScaleApplied(it) },
                onRefreshChange = { refresh = it; prefs.refreshRate = it },
                onContinue = { step = OnboardStep.READY }
            )
            OnboardStep.READY -> ReadyScreen(onContinue = { step = OnboardStep.PICK_APPS })
            OnboardStep.PICK_APPS -> AppPickScreen(
                apps = apps,
                onDone = { desktop, dock ->
                    prefs.desktopApps = desktop
                    prefs.dockApps = dock.take(7)
                    prefs.onboardingDone = true
                    onFinished()
                }
            )
        }
    }
}

@Composable
private fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(1f) }
    var sheen by remember { mutableStateOf(false) }
    val sheenAnim by animateFloatAsState(if (sheen) 1f else -1f, animationSpec = tween(700), label = "sheen")
    Box(
        modifier = modifier
            .scale(press.value)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xAA5AA9FF), Color(0xCC2F6BFF), Color(0xAA6BCBFF))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(28.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        sheen = true
                        scope.launch { press.animateTo(0.96f, tween(90)) }
                        tryAwaitRelease()
                        scope.launch { press.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
                        sheen = false
                        onClick()
                    }
                )
            }
            .padding(horizontal = 34.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    val x = size.width * sheenAnim
                    drawRect(
                        Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
                            start = Offset(x - 80f, 0f),
                            end = Offset(x + 80f, size.height)
                        )
                    )
                }
        )
        Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun WelcomeOnboarding(onContinue: () -> Unit) {
    val t = rememberInfiniteTransition(label = "bg")
    val shift by t.animateFloat(
        initialValue = 0f, targetValue = 1000f,
        animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Reverse),
        label = "shift"
    )
    var showBadge by remember { mutableStateOf(false) }
    var showButton by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1400)
        showBadge = true
        delay(700)
        showButton = true
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFFFFFFFF), Color(0xFFDCC6FF), Color(0xFFFFBEDF)),
                        start = Offset(shift - 200f, 0f),
                        end = Offset(size.width + shift / 2f, size.height)
                    )
                )
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(visible = showBadge, enter = fadeIn(tween(700)) + scaleIn(initialScale = 0.85f, animationSpec = tween(700))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFFF3B5C), Color(0xFFFFFFFF), Color(0xFF1A1A1A))))
                            .border(1.dp, Color.White.copy(0.6f), RoundedCornerShape(32.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("16", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("MagicOS 16", fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF2A2140))
                    Spacer(Modifier.height(8.dp))
                    Text("Добро пожаловать", fontSize = 18.sp, color = Color(0xFF5A4A70))
                }
            }
            Spacer(Modifier.height(40.dp))
            AnimatedVisibility(visible = showButton, enter = fadeIn(tween(500)) + scaleIn(initialScale = 0.9f)) {
                GlassButton(text = "Продолжить", onClick = onContinue)
            }
        }
    }
}

@Composable
private fun ScaleSetupScreen(
    initialScale: Float,
    initialRefresh: Int,
    onScaleChange: (Float) -> Unit,
    onRefreshChange: (Int) -> Unit,
    onContinue: () -> Unit
) {
    var loading by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(initialScale.coerceIn(0.75f, 1.1f)) }
    var refresh by remember { mutableIntStateOf(initialRefresh) }
    LaunchedEffect(Unit) { delay(1600); loading = false }

    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFF8F5FF), Color(0xFFE7DDFF), Color(0xFFFFE3F1))))) {
        AnimatedVisibility(visible = loading, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Подготовка размера экрана", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF352A52))
                    Spacer(Modifier.height(16.dp))
                    GlassWaveLoader()
                }
            }
        }
        AnimatedVisibility(visible = !loading, enter = fadeIn(tween(400))) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Настройка масштаба экрана", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A2140))
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    GlassCard(Modifier.weight(0.95f).fillMaxHeight()) {
                        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Предпросмотр", fontWeight = FontWeight.SemiBold, color = Color(0xFF352A52), fontSize = 14.sp)
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(0.82f)
                                        .fillMaxHeight(0.72f)
                                        .graphicsLayer { scaleX = scale; scaleY = scale }
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color.White.copy(0.65f))
                                        .border(1.dp, Color.White.copy(0.8f), RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(Color(0xFF7AB8FF), Color(0xFFB388FF)))))
                                        Spacer(Modifier.height(8.dp))
                                        Text("Размер экрана", color = Color(0xFF352A52), fontSize = 13.sp)
                                        Text("${(scale * 100).roundToInt()}%", color = Color(0xFF6D5A8A), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                    GlassCard(Modifier.weight(1.05f).fillMaxHeight()) {
                        Column(
                            Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState())
                        ) {
                            Text("Размер экрана", fontWeight = FontWeight.SemiBold, color = Color(0xFF352A52), fontSize = 15.sp)
                            Text("Рекомендовано: 90% для этого экрана", color = Color(0xFF6D5A8A), fontSize = 12.sp)
                            Slider(
                                value = scale,
                                onValueChange = { scale = it },
                                onValueChangeFinished = { onScaleChange(scale) },
                                valueRange = 0.75f..1.1f,
                                colors = SliderDefaults.colors(thumbColor = Color(0xFF4E8DFF), activeTrackColor = Color(0xFF6AA7FF), inactiveTrackColor = Color.White.copy(0.5f))
                            )
                            Text("Текущее: ${(scale * 100).roundToInt()}%", color = Color(0xFF352A52), fontSize = 13.sp)
                            Spacer(Modifier.height(10.dp))
                            Text("Частота обновления", fontWeight = FontWeight.SemiBold, color = Color(0xFF352A52), fontSize = 15.sp)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(60, 90, 120).forEach { hz ->
                                    RefreshChip(selected = refresh == hz, text = "$hz Гц", onClick = { refresh = hz; onRefreshChange(hz) })
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            RefreshBallSim(refresh = refresh)
                            Spacer(Modifier.height(14.dp))
                            GlassButton(text = "Продолжить", onClick = { onScaleChange(scale); onContinue() }, modifier = Modifier.align(Alignment.End))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = 0.35f))
            .border(1.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(28.dp))
    ) { content() }
}

@Composable
private fun RefreshChip(selected: Boolean, text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Brush.linearGradient(listOf(Color(0xAA5AA9FF), Color(0xCC2F6BFF))) else Brush.linearGradient(listOf(Color.White.copy(0.5f), Color.White.copy(0.3f))))
            .border(1.dp, Color.White.copy(0.7f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) { Text(text, color = if (selected) Color.White else Color(0xFF352A52), fontWeight = FontWeight.Medium) }
}

@Composable
private fun GlassWaveLoader() {
    val t = rememberInfiniteTransition(label = "wave")
    val x by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "x")
    Box(
        Modifier.width(260.dp).height(16.dp).clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(0.35f)).border(1.dp, Color.White.copy(0.7f), RoundedCornerShape(12.dp))
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(0.45f)
                .offset { IntOffset(((260.dp.toPx() * (x * 1.4f - 0.2f))).roundToInt(), 0) }
                .background(Brush.horizontalGradient(listOf(Color(0x00FFFFFF), Color(0xAA8FD3FF), Color(0xCCFFFFFF), Color(0xAA8FD3FF), Color(0x00FFFFFF))))
        )
    }
}

@Composable
private fun RefreshBallSim(refresh: Int) {
    val period = when (refresh) { 60 -> 700; 90 -> 520; else -> 360 }
    val t = rememberInfiniteTransition(label = "ball")
    val y by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(period, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "y"
    )
    val trail = if (refresh == 60) 0.25f else if (refresh == 90) 0.12f else 0.04f
    Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(0.25f)).border(1.dp, Color.White.copy(0.5f), RoundedCornerShape(20.dp)), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.padding(bottom = 10.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(0.5f)))
        Box(
            Modifier
                .offset { IntOffset(0, (-90 * y).dp.roundToPx()) }
                .size(30.dp)
                .graphicsLayer { alpha = 1f - trail * (1f - y) * 0.2f }
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF9ED0FF), Color(0xFF3D7EFF))))
        )
    }
}

@Composable
private fun ReadyScreen(onContinue: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFF8F5FF), Color(0xFFE7DDFF), Color(0xFFFFE3F1)))), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Добро пожаловать на рабочий стол", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A2140), textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            GlassButton(text = "Продолжить", onClick = onContinue)
        }
    }
}

private enum class PickTarget { NONE, DESKTOP, DOCK, BOTH }

@Composable
private fun AppPickScreen(apps: List<AppEntry>, onDone: (Set<String>, List<String>) -> Unit) {
    val picks = remember { mutableStateOf(mapOf<String, PickTarget>()) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(0.15f))) {
        Box(Modifier.fillMaxSize().blur(20.dp).background(Color.White.copy(0.05f)))
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlassCard(Modifier.fillMaxWidth(0.72f).fillMaxHeight(0.82f)) {
                Column(Modifier.padding(24.dp)) {
                    Text("Настройте свой рабочий стол под себя", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A2140))
                    Spacer(Modifier.height(8.dp))
                    Text("Выберите приложения, которые будут на главном экране", color = Color(0xFF5A4A70))
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(Modifier.weight(1f)) {
                        items(apps, key = { it.packageName }) { app ->
                            val target = picks.value[app.packageName] ?: PickTarget.NONE
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(0.25f)).padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIcon(app, 42.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(app.label, Modifier.weight(1f), color = Color(0xFF2A2140), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                PickMini("Стол", target == PickTarget.DESKTOP || target == PickTarget.BOTH) {
                                    val next = when (target) { PickTarget.NONE -> PickTarget.DESKTOP; PickTarget.DOCK -> PickTarget.BOTH; PickTarget.DESKTOP -> PickTarget.NONE; PickTarget.BOTH -> PickTarget.DOCK }
                                    picks.value = picks.value + (app.packageName to next)
                                }
                                Spacer(Modifier.width(6.dp))
                                PickMini("Док", target == PickTarget.DOCK || target == PickTarget.BOTH) {
                                    val next = when (target) { PickTarget.NONE -> PickTarget.DOCK; PickTarget.DESKTOP -> PickTarget.BOTH; PickTarget.DOCK -> PickTarget.NONE; PickTarget.BOTH -> PickTarget.DESKTOP }
                                    picks.value = picks.value + (app.packageName to next)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        GlassButton(text = "Готово", onClick = {
                            val desktop = picks.value.filter { it.value == PickTarget.DESKTOP || it.value == PickTarget.BOTH }.keys
                            val dock = picks.value.filter { it.value == PickTarget.DOCK || it.value == PickTarget.BOTH }.keys.toList()
                            onDone(desktop, dock)
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun PickMini(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFF4E8DFF) else Color.White.copy(0.45f))
            .clickable { onClick() }.padding(horizontal = 10.dp, vertical = 6.dp)
    ) { Text(text, color = if (selected) Color.White else Color(0xFF352A52), fontSize = 12.sp) }
}

@Composable
private fun AppIcon(app: AppEntry, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bmp = remember(app.packageName) { (app.icon as? BitmapDrawable)?.bitmap ?: runCatching {
        val d = app.icon
        val b = android.graphics.Bitmap.createBitmap(maxOf(1, d.intrinsicWidth), maxOf(1, d.intrinsicHeight), android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b); d.setBounds(0, 0, c.width, c.height); d.draw(c); b
    }.getOrNull() }
    if (bmp != null) {
        Image(bitmap = bmp.asImageBitmapCompose(), contentDescription = app.label, modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.23f)), contentScale = ContentScale.Crop)
    } else {
        Box(modifier.size(size).clip(RoundedCornerShape(size * 0.23f)).background(Color.Gray), contentAlignment = Alignment.Center) { Text(app.label.take(1), color = Color.White) }
    }
}

private enum class DrawerSide { LEFT, CENTER, RIGHT, NONE }

@Composable
private fun DesktopScreen(
    prefs: Prefs,
    apps: List<AppEntry>,
    wallpaperUri: String?,
    onPickWallpaper: () -> Unit
) {
    val context = LocalContext.current
    var desktopPkgs by remember { mutableStateOf(prefs.desktopApps.toList()) }
    var dockPkgs by remember { mutableStateOf(prefs.dockApps) }
    var drawer by remember { mutableStateOf(DrawerSide.NONE) }
    var showSettings by remember { mutableStateOf(false) }
    var settingsWindowed by remember { mutableStateOf(false) }
    var contextMenuAt by remember { mutableStateOf<Offset?>(null) }
    var launchingApp by remember { mutableStateOf<AppEntry?>(null) }
    var unlock by remember { mutableStateOf(true) }

    val appMap = remember(apps) { apps.associateBy { it.packageName } }
    val desktopApps = desktopPkgs.mapNotNull { appMap[it] }
    val dockApps = dockPkgs.mapNotNull { appMap[it] }

    LaunchedEffect(unlock) { if (unlock) { delay(1800); unlock = false } }

    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures(
                onLongPress = { pos -> contextMenuAt = pos },
                onTap = { contextMenuAt = null }
            )
        }
    ) {
        // Desktop grid
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp).padding(bottom = 90.dp)) {
            LazyVerticalGrid(columns = GridCells.Adaptive(minSize = 110.dp), modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(desktopApps, key = { _, a -> a.packageName }) { idx, app ->
                    val visible = !unlock
                    val delayMs = (idx / 6) * 90
                    val animScale by animateFloatAsState(if (visible) 1f else 0.7f, tween(260, delayMillis = delayMs, easing = FastOutSlowInEasing), label = "us$idx")
                    val animAlpha by animateFloatAsState(if (visible) 1f else 0f, tween(220, delayMillis = delayMs), label = "ua$idx")
                    Column(
                        Modifier.graphicsLayer { scaleX = animScale; scaleY = animScale; alpha = animAlpha }
                            .clip(RoundedCornerShape(20.dp)).clickable {
                                launchingApp = app
                            }.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppIcon(app, 64.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(app.label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }

        // Dock bottom-left
        val dockScale by animateFloatAsState(if (!unlock) 1f else 0.8f, tween(260, delayMillis = 350), label = "dock")
        Box(Modifier.align(Alignment.BottomStart).padding(20.dp).graphicsLayer { scaleX = dockScale; scaleY = dockScale; alpha = dockScale }) {
            Row(
                Modifier.clip(RoundedCornerShape(28.dp)).background(Color.White.copy(0.22f)).border(1.dp, Color.White.copy(0.35f), RoundedCornerShape(28.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dockApps.isEmpty()) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(0.18f)), contentAlignment = Alignment.Center) {
                        Text("+", color = Color.White, fontSize = 22.sp)
                    }
                } else {
                    dockApps.take(7).forEach { app ->
                        Box(Modifier.padding(horizontal = 4.dp).clickable { launchingApp = app }) { AppIcon(app, 52.dp) }
                    }
                }
            }
        }

        // Swipe-up zones for app drawer
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(28.dp).pointerInput(Unit) {
            detectDragGestures { change, drag ->
                if (drag.y < -30f) {
                    val w = size.width
                    drawer = when {
                        change.position.x < w * 0.33f -> DrawerSide.LEFT
                        change.position.x > w * 0.66f -> DrawerSide.RIGHT
                        else -> DrawerSide.CENTER
                    }
                }
            }
        })

        if (drawer != DrawerSide.NONE) {
            AppDrawer(
                apps = apps,
                side = drawer,
                onDismiss = { drawer = DrawerSide.NONE },
                onPlace = { app, target ->
                    if (target == PickTarget.DESKTOP || target == PickTarget.BOTH) {
                        if (app.packageName !in desktopPkgs) { desktopPkgs = desktopPkgs + app.packageName; prefs.desktopApps = desktopPkgs.toSet() }
                    }
                    if (target == PickTarget.DOCK || target == PickTarget.BOTH) {
                        if (app.packageName !in dockPkgs && dockPkgs.size < 7) { dockPkgs = dockPkgs + app.packageName; prefs.dockApps = dockPkgs }
                    }
                    drawer = DrawerSide.NONE
                }
            )
        }

        if (contextMenuAt != null) {
            DesktopContextMenu(
                at = contextMenuAt!!,
                onDismiss = { contextMenuAt = null },
                onWallpaper = { contextMenuAt = null; onPickWallpaper() },
                onSettings = { contextMenuAt = null; showSettings = true; settingsWindowed = false }
            )
        }

        if (showSettings) {
            SettingsScreen(
                prefs = prefs,
                windowed = settingsWindowed,
                onToggleWindow = { settingsWindowed = !settingsWindowed },
                onClose = { showSettings = false }
            )
        }

        LaunchOverlay(app = launchingApp, prefs = prefs, onDone = { app ->
            launchingApp = null
            runCatching {
                val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)
                if (launch != null) context.startActivity(launch)
                else Toast.makeText(context, "Не удалось открыть", Toast.LENGTH_SHORT).show()
            }
        })
    }
}

@Composable
private fun AppDrawer(apps: List<AppEntry>, side: DrawerSide, onDismiss: () -> Unit, onPlace: (AppEntry, PickTarget) -> Unit) {
    var selected by remember { mutableStateOf<AppEntry?>(null) }
    val align = when (side) { DrawerSide.LEFT -> Alignment.BottomStart; DrawerSide.RIGHT -> Alignment.BottomEnd; else -> Alignment.BottomCenter }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(0.25f)).clickable { onDismiss() }) {
        Box(Modifier.align(align).padding(16.dp).fillMaxWidth(if (side == DrawerSide.CENTER) 0.62f else 0.42f).fillMaxHeight(0.72f)
            .clip(RoundedCornerShape(28.dp)).background(Color(0xEEFBF8FF)).border(1.dp, Color.White.copy(0.7f), RoundedCornerShape(28.dp))
            .clickable(enabled = false) {}
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Приложения", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A2140))
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(apps, key = { it.packageName }) { app ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(0.45f)).clickable { selected = app }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(app, 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(app.label, color = Color(0xFF2A2140), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (selected != null) {
                    val app = selected!!
                    Text("Добавить: ${app.label}", color = Color(0xFF352A52), fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PickMini("Стол", false) { onPlace(app, PickTarget.DESKTOP) }
                        PickMini("Док", false) { onPlace(app, PickTarget.DOCK) }
                        PickMini("Оба", false) { onPlace(app, PickTarget.BOTH) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopContextMenu(at: Offset, onDismiss: () -> Unit, onWallpaper: () -> Unit, onSettings: () -> Unit) {
    val density = LocalDensity.current
    val x = with(density) { at.x.toDp() }
    val y = with(density) { at.y.toDp() }
    Box(Modifier.fillMaxSize().clickable { onDismiss() }) {
        GlassCard(Modifier.offset(x = x, y = y).width(220.dp)) {
            Column(Modifier.padding(10.dp)) {
                MenuRow("Изменить обои", Icons.Default.Wallpaper, onWallpaper)
                MenuRow("Настройки", Icons.Default.Settings, onSettings)
            }
        }
    }
}

@Composable
private fun MenuRow(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Color(0xFF352A52))
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color(0xFF352A52))
    }
}

@Composable
private fun SettingsScreen(prefs: Prefs, windowed: Boolean, onToggleWindow: () -> Unit, onClose: () -> Unit) {
    var page by remember { mutableStateOf("root") }
    var winOffset by remember { mutableStateOf(Offset(120f, 80f)) }
    val content: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (page != "root") {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = Color(0xFF352A52), modifier = Modifier.clickable { page = "root" }.padding(4.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(when (page) { "anim" -> "Анимации"; "about" -> "О планшете"; else -> "Настройки" }, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A2140), modifier = Modifier.weight(1f))
                if (!windowed) {
                    Icon(Icons.Default.OpenInFull, contentDescription = "В окно", tint = Color(0xFF352A52), modifier = Modifier.clickable { onToggleWindow() }.padding(6.dp))
                }
                Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = Color(0xFF352A52), modifier = Modifier.clickable { onClose() }.padding(6.dp))
            }
            Spacer(Modifier.height(14.dp))
            when (page) {
                "root" -> {
                    SettingsItem("Анимации") { page = "anim" }
                    SettingsItem("О планшете") { page = "about" }
                    SettingsItem("Icon pack") { page = "iconpack" }
                }
                "anim" -> AnimationSettings(prefs)
                "about" -> AboutSettings()
                "iconpack" -> IconPackSettings(prefs)
            }
        }
    }

    if (windowed) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.offset { IntOffset(winOffset.x.roundToInt(), winOffset.y.roundToInt()) }
                    .size(width = 520.dp, height = 620.dp)
                    .clip(RoundedCornerShape(28.dp)).background(Color(0xF2FBF8FF)).border(1.dp, Color.White.copy(0.8f), RoundedCornerShape(28.dp))
            ) {
                Column {
                    Box(Modifier.fillMaxWidth().height(44.dp).background(Color.White.copy(0.35f)).pointerInput(Unit) {
                        detectDragGestures { _, drag -> winOffset += drag }
                    }, contentAlignment = Alignment.Center) {
                        Box(Modifier.width(50.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF9A8AB5)))
                    }
                    Box(Modifier.weight(1f)) { content() }
                }
            }
        }
    } else {
        Box(Modifier.fillMaxSize().background(Color(0xFFF7F3FF))) { content() }
        // bottom-right window toggle hint already in top bar; spec said bottom-right - add it
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.BottomEnd) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(0.7f)).border(1.dp, Color.White.copy(0.9f), RoundedCornerShape(16.dp)).clickable { onToggleWindow() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.OpenInFull, contentDescription = "Окно", tint = Color(0xFF352A52))
            }
        }
    }
}

@Composable
private fun SettingsItem(title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(0.55f)).clickable { onClick() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, color = Color(0xFF2A2140), modifier = Modifier.weight(1f))
        Text("›", color = Color(0xFF7A6A93), fontSize = 22.sp)
    }
}

@Composable
private fun AnimationSettings(prefs: Prefs) {
    var openSpeed by remember { mutableFloatStateOf(prefs.openAnimSpeed) }
    var closeSpeed by remember { mutableFloatStateOf(prefs.closeAnimSpeed) }
    var bounce by remember { mutableFloatStateOf(prefs.closeBounce) }
    var tilt by remember { mutableStateOf(prefs.windowTilt) }
    var arc by remember { mutableFloatStateOf(prefs.closeArc) }
    var offX by remember { mutableFloatStateOf(prefs.iconOffsetX) }
    var offY by remember { mutableFloatStateOf(prefs.iconOffsetY) }

    LazyColumn {
        item { Text("Скорость открытия: ${"%.2f".format(openSpeed)}x", color = Color(0xFF352A52)) }
        item { Slider(openSpeed, { openSpeed = it; prefs.openAnimSpeed = it }, valueRange = 0.5f..1.8f) }
        item { Text("Скорость закрытия: ${"%.2f".format(closeSpeed)}x", color = Color(0xFF352A52)) }
        item { Slider(closeSpeed, { closeSpeed = it; prefs.closeAnimSpeed = it }, valueRange = 0.5f..1.8f) }
        item { Text("Отскок при закрытии: ${(bounce * 100).roundToInt()}%", color = Color(0xFF352A52)) }
        item { Slider(bounce, { bounce = it; prefs.closeBounce = it }, valueRange = 0f..0.4f) }
        item { Spacer(Modifier.height(8.dp)); Text("Бета-тесты", fontWeight = FontWeight.SemiBold, color = Color(0xFF352A52)) }
        item { Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Наклон окон", Modifier.weight(1f), color = Color(0xFF352A52))
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (tilt) Color(0xFF4E8DFF) else Color.White.copy(0.6f)).clickable { tilt = !tilt; prefs.windowTilt = tilt }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(if (tilt) "Вкл" else "Выкл", color = if (tilt) Color.White else Color(0xFF352A52))
            }
        } }
        item { Text("Дуга закрытия: ${(arc * 100).roundToInt()}% (по умолч. 10%)", color = Color(0xFF352A52)) }
        item { Slider(arc, { arc = it; prefs.closeArc = it }, valueRange = 0f..0.3f) }
        item { Text("Смещение иконок X: ${offX.roundToInt()}dp", color = Color(0xFF352A52)) }
        item { Slider(offX, { offX = it; prefs.iconOffsetX = it }, valueRange = -30f..30f) }
        item { Text("Смещение иконок Y: ${offY.roundToInt()}dp", color = Color(0xFF352A52)) }
        item { Slider(offY, { offY = it; prefs.iconOffsetY = it }, valueRange = -30f..30f) }
        item { Spacer(Modifier.height(8.dp)); Text("Анимация разблокировки: Huawei обычная", color = Color(0xFF6D5A8A)) }
        item { Text("Остальные анимации — в бета-тестах, в скором времени.", color = Color(0xFF8A7AA5), fontSize = 13.sp) }
    }
}

@Composable
private fun AboutSettings() {
    val ctx = LocalContext.current
    val device = "${Build.MANUFACTURER} ${Build.MODEL}"
    Column {
        Box(
            Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFDCC6FF), Color(0xFFFFBEDF))))
                .border(1.dp, Color.White.copy(0.7f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("MagicOS 16", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A2140))
                Text("Huawei Pad Launcher", color = Color(0xFF5A4A70))
            }
        }
        Spacer(Modifier.height(16.dp))
        InfoLine("Система", "MagicOS 16")
        InfoLine("Устройство", device)
        InfoLine("Тип", "Планшет / Лаунчер")
        InfoLine("Версия приложения", "1.0.0")
        InfoLine("Android", Build.VERSION.RELEASE ?: "-")
    }
}

@Composable
private fun InfoLine(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(0.5f)).padding(14.dp)) {
        Text(k, Modifier.weight(1f), color = Color(0xFF6D5A8A))
        Text(v, color = Color(0xFF2A2140), fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun IconPackSettings(prefs: Prefs) {
    var current by remember { mutableStateOf(prefs.iconPack ?: "Системный (по умолчанию)") }
    val options = listOf("Системный (по умолчанию)", "MagicOS Glass", "Huawei Classic", "Minimal White")
    Column {
        Text("Выберите icon pack. По умолчанию используется тот, который на телефоне.", color = Color(0xFF5A4A70))
        Spacer(Modifier.height(10.dp))
        options.forEach { opt ->
            val selected = current == opt
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (selected) Color(0xFF4E8DFF).copy(0.18f) else Color.White.copy(0.45f))
                    .clickable { current = opt; prefs.iconPack = if (opt.startsWith("Системный")) null else opt }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(opt, Modifier.weight(1f), color = Color(0xFF2A2140))
                if (selected) Text("✓", color = Color(0xFF2F6BFF), fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Примечание: полноценная подгрузка внешних icon pack может требовать отдельного парсера пакетов. Сейчас сохранение выбора и UI готовы.", color = Color(0xFF8A7AA5), fontSize = 12.sp)
    }
}

@Composable
private fun LaunchOverlay(app: AppEntry?, prefs: Prefs, onDone: (AppEntry) -> Unit) {
    val anim = remember { Animatable(0f) }
    var showing by remember { mutableStateOf<AppEntry?>(null) }
    LaunchedEffect(app) {
        if (app != null) {
            showing = app
            anim.snapTo(0f)
            anim.animateTo(1f, tween((320 / prefs.openAnimSpeed).roundToInt().coerceIn(120, 700), easing = FastOutSlowInEasing))
            onDone(app)
            delay(120)
            anim.animateTo(0f, tween(180))
            showing = null
        }
    }
    val a = showing
    if (a != null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = anim.value * 0.35f }.background(Color.Black)
            )
            Box(
                Modifier.size(96.dp + (900.dp * anim.value)).graphicsLayer {
                    alpha = 0.2f + anim.value * 0.8f
                    rotationX = if (prefs.windowTilt) (1f - anim.value) * -8f else 0f
                }
                .clip(RoundedCornerShape((32 - 16 * anim.value).dp.coerceAtLeast(0.dp)))
                .background(Color(0xFFF6F2FF)),
                contentAlignment = Alignment.Center
            ) {
                if (anim.value < 0.55f) AppIcon(a, 72.dp)
            }
        }
    }
}
