package app.olenemer

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.olenemer.data.Metrics
import app.olenemer.data.OverlayConfig
import app.olenemer.data.SettingsRepository
import app.olenemer.overlay.OverlayMode
import app.olenemer.overlay.OverlayService
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        window.decorView.systemUiVisibility = 0
        setContent {
            val olenemerColors = darkColorScheme(
                primary = Color(0xFF1685FF), onPrimary = Color.White,
                primaryContainer = Color(0xFF243F70), onPrimaryContainer = Color(0xFFD8E9FF),
                secondary = Color(0xFF8FB9FF), onSecondary = Color(0xFF061A30),
                background = Color.Black, onBackground = Color(0xFFEAF1FA),
                surface = Color(0xFF1B2430), onSurface = Color(0xFFEAF1FA),
                surfaceVariant = Color(0xFF243247), onSurfaceVariant = Color(0xFFAAB8C9),
                outline = Color(0xFF35465D), error = Color(0xFFFF626D)
            )
            MaterialTheme(colorScheme = olenemerColors) {
                Surface(Modifier.fillMaxSize().systemBarsPadding(), color = MaterialTheme.colorScheme.background) {
                    MainScreen(tick)
                }
            }
        }
    }

    override fun onResume() { super.onResume(); tick++ }
}

@Composable
fun MainScreen(tick: Int) {
    val ctx = LocalContext.current
    val repo = remember { SettingsRepository(ctx) }
    var cfg by remember { mutableStateOf(repo.load()) }
    var running by remember { mutableStateOf(OverlayService.running) }
    var hasPerm by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var editingPositions by remember { mutableStateOf(false) }

    LaunchedEffect(tick) {
        running = OverlayService.running
        hasPerm = Settings.canDrawOverlays(ctx)
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun update(new: OverlayConfig) {
        cfg = new
        repo.save(new)
        if (running) ctx.startService(OverlayService.intent(ctx, OverlayService.ACTION_REFRESH))
    }

    fun setMode(m: OverlayMode) {
        if (running) ctx.startService(OverlayService.intent(ctx, OverlayService.ACTION_MODE, m))
    }
    fun move(i: Int, delta: Int) {
        val j = i + delta
        if (j !in cfg.items.indices) return
        val l = cfg.items.toMutableList()
        java.util.Collections.swap(l, i, j)
        update(cfg.copy(items = l))
    }
    fun toggle(i: Int) {
        val l = cfg.items.toMutableList()
        l[i] = l[i].copy(enabled = !l[i].enabled)
        update(cfg.copy(items = l))
    }

    if (editingPositions) {
        PositionEditor(
            config = cfg,
            onBack = { editingPositions = false },
            onChange = { new -> update(new) },
            onReset = { update(cfg.copy(alliesX = 0f, alliesY = 0.05f, enemiesX = 1f, enemiesY = 0.05f)) }
        )
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Оленемер", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = { editingPositions = true }) {
                    Text("✎", fontSize = 30.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2430))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (running) "Оверлей включён" else "Оверлей выключен", style = MaterialTheme.typography.titleMedium)
                    if (!hasPerm) Text("Нужно разрешение «Поверх других приложений».")
                    Button(onClick = {
                        when {
                            running -> {
                                ctx.startService(OverlayService.intent(ctx, OverlayService.ACTION_STOP)); running = false
                            }
                            !hasPerm -> ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                            else -> {
                                if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                ContextCompat.startForegroundService(ctx, OverlayService.intent(ctx, OverlayService.ACTION_START))
                                running = true
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(when { running -> "Остановить оверлей"; !hasPerm -> "Выдать разрешение"; else -> "Запустить оверлей" })
                    }
                    Text("Демо (пока без захвата экрана):", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { setMode(OverlayMode.LOADING) }, enabled = running) { Text("Загрузка") }
                        OutlinedButton(onClick = { setMode(OverlayMode.BATTLE) }, enabled = running) { Text("Бой") }
                        OutlinedButton(onClick = { setMode(OverlayMode.HIDDEN) }, enabled = running) { Text("Скрыть") }
                    }
                }
            }
        }
        item { Text("Содержимое оверлея", style = MaterialTheme.typography.titleMedium) }
        itemsIndexed(cfg.items) { i, item ->
            val m = Metrics.byId(item.id) ?: return@itemsIndexed
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2430))) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = item.enabled, onCheckedChange = { toggle(i) })
                    Column(Modifier.weight(1f)) {
                        Text(m.title, style = MaterialTheme.typography.titleSmall)
                        Text(m.description, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { move(i, -1) }, enabled = i > 0) { Text("▲") }
                    TextButton(onClick = { move(i, 1) }, enabled = i < cfg.items.lastIndex) { Text("▼") }
                }
            }
        }
        item { Text("Отображение", style = MaterialTheme.typography.titleMedium) }
        item { SwitchRow("Никнейм на загрузочном экране", cfg.nickOnLoading) { update(cfg.copy(nickOnLoading = it)) } }
        item { SwitchRow("Никнейм в бою", cfg.nickInBattle) { update(cfg.copy(nickInBattle = it)) } }
        item { SwitchRow("Клан-тег", cfg.clanTag) { update(cfg.copy(clanTag = it)) } }
        item { SwitchRow("Подписи показателей (WR, WN7…)", cfg.labels) { update(cfg.copy(labels = it)) } }
        item { SwitchRow("Цвета по рейтингу", cfg.colors) { update(cfg.copy(colors = it)) } }
    }
}

@Composable
private fun PositionEditor(
    config: OverlayConfig,
    onBack: () -> Unit,
    onChange: (OverlayConfig) -> Unit,
    onReset: () -> Unit
) {
    val density = LocalDensity.current
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Назад") }
            Text("Расположение команд", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        }
        Text("Перетаскивай блоки по экрану. Слева — союзники, справа — противники.", style = MaterialTheme.typography.bodyMedium)
        BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.large)
                .background(Color(0xFF101923)).padding(8.dp)
        ) {
            val previewW = maxWidth
            val previewH = maxHeight
            val cardW = previewW * 0.22f
            val cardH = previewH * 0.72f
            val availWpx = with(density) { (previewW - cardW).toPx() }.coerceAtLeast(1f)
            val availHpx = with(density) { (previewH - cardH).toPx() }.coerceAtLeast(1f)

            TeamPreview(
                title = "СОЮЗНИКИ", left = true, x = config.alliesX, y = config.alliesY,
                cardW = cardW, cardH = cardH, availableWpx = availWpx, availableHpx = availHpx,
                onDrag = { x, y -> onChange(config.copy(alliesX = x, alliesY = y)) }
            )
            TeamPreview(
                title = "ПРОТИВНИКИ", left = false, x = config.enemiesX, y = config.enemiesY,
                cardW = cardW, cardH = cardH, availableWpx = availWpx, availableHpx = availHpx,
                onDrag = { x, y -> onChange(config.copy(enemiesX = x, enemiesY = y)) }
            )
            Text("ПРЕДПРОСМОТР ЭКРАНА БОЯ", Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp),
                color = Color(0xFF718096), style = MaterialTheme.typography.labelSmall)
        }
        Text("Положение по горизонтали", style = MaterialTheme.typography.titleSmall)
        Text("Союзники: ${(config.alliesX * 100).roundToInt()}% от левого до правого края", style = MaterialTheme.typography.bodySmall)
        Slider(value = config.alliesX, onValueChange = { onChange(config.copy(alliesX = it)) })
        Text("Противники: ${(config.enemiesX * 100).roundToInt()}% от левого до правого края", style = MaterialTheme.typography.bodySmall)
        Slider(value = config.enemiesX, onValueChange = { onChange(config.copy(enemiesX = it)) })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = onReset) { Text("По умолчанию") }
            Button(onClick = onBack) { Text("Готово") }
        }
    }
}

@Composable
private fun TeamPreview(
    title: String,
    left: Boolean,
    x: Float,
    y: Float,
    cardW: androidx.compose.ui.unit.Dp,
    cardH: androidx.compose.ui.unit.Dp,
    availableWpx: Float,
    availableHpx: Float,
    onDrag: (Float, Float) -> Unit
) {
    var posX by remember(left) { mutableStateOf(x.coerceIn(0f, 1f)) }
    var posY by remember(left) { mutableStateOf(y.coerceIn(0f, 1f)) }
    LaunchedEffect(x, y) { posX = x.coerceIn(0f, 1f); posY = y.coerceIn(0f, 1f) }
    val accent = if (left) Color(0xFF1685FF) else Color(0xFFFF626D)
    Column(
        Modifier.offset { IntOffset((availableWpx * posX).roundToInt(), (availableHpx * posY).roundToInt()) }
            .width(cardW).height(cardH)
            .clip(MaterialTheme.shapes.medium)
            .background(Color(0xDD1B2430))
            .pointerInput(left, availableWpx, availableHpx) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    posX = (posX + dragAmount.x / availableWpx).coerceIn(0f, 1f)
                    posY = (posY + dragAmount.y / availableHpx).coerceIn(0f, 1f)
                    onDrag(posX, posY)
                }
            }
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(title, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        repeat(7) { index ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(4.dp, 24.dp).background(accent, RectangleShape))
                Column(Modifier.padding(start = 4.dp)) {
                    Text("Игрок ${index + 1}", color = Color.White, fontSize = 9.sp, maxLines = 1)
                    Text("1200  52.4%", color = Color(0xFFAAB8C9), fontSize = 8.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
