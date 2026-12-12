package com.tilscan.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.*
import kotlinx.coroutines.delay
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlin.random.Random

const val SHOPPER = "Tilly"

private val Berry = Color(0xFF56258B)
private val Raspberry = Color(0xFFC51B64)
private val Mist = Color(0xFFFAF7FF)
private val Lavender = Color(0xFFEFE6FC)
private val Mint = Color(0xFF70E5C0)
private val PaleMint = Color(0xFFCCF8E9)
private val DeepMint = Color(0xFF075942)
private val Gold = Color(0xFFFFEBAB)
private val Plum = Color(0xFF2D1B40)
private val Ink = Color(0xFF594967)

private val BerryAndMint = lightColorScheme(
    primary = Berry, onPrimary = Color.White,
    secondary = Raspberry, onSecondary = Color.White,
    tertiary = Mint, onTertiary = DeepMint,
    background = Mist, onBackground = Plum,
    surface = Mist, onSurface = Plum,
    surfaceVariant = Lavender, onSurfaceVariant = Ink,
)

enum class Screen { WELCOME, SHOPPING, CHECK, RECEIPT }

class BasketItem(val id: Long, val barcode: String, product: Product? = null) {
    var product by mutableStateOf(product)
}

class MainActivity : ComponentActivity() {
    private var screen by mutableStateOf(Screen.WELCOME)
    private val basket = mutableStateListOf<BasketItem>()
    private var scanId by mutableLongStateOf(0L)

    private lateinit var sounds: SoundPool
    private var scanChime = 0
    private var checkoutChime = 0

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            intent.getStringExtra(DataWedge.EXTRA_DATA)?.trim()?.takeIf { it.isNotEmpty() }?.let(::onScan)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // One stream keeps rapid scans from stacking up.
        sounds = SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            ).build()
        scanChime = sounds.load(this, R.raw.scan_chime, 1)
        checkoutChime = sounds.load(this, R.raw.checkout_chime, 1)
        DataWedge.setUpProfile(this)
        setContent {
            MaterialTheme(colorScheme = BerryAndMint) {
                App(
                    screen = screen,
                    scanId = scanId,
                    basket = basket,
                    onStart = { screen = Screen.SHOPPING },
                    onRemove = { item -> basket.remove(item) },
                    onUndo = { item -> basket.add(basket.count { it.id > item.id }, item) },
                    onFinish = { if (Random.nextInt(4) == 0) screen = Screen.CHECK else showReceipt() },
                    onCheckDone = ::showReceipt,
                    onNewShop = { basket.clear(); screen = Screen.WELCOME },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(DataWedge.SCAN_ACTION).apply { addCategory(Intent.CATEGORY_DEFAULT) }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onPause() {
        unregisterReceiver(receiver)
        sounds.autoPause()
        super.onPause()
    }

    override fun onDestroy() {
        sounds.release()
        super.onDestroy()
    }

    private fun showReceipt() {
        if (screen == Screen.RECEIPT) return
        screen = Screen.RECEIPT
        sounds.play(checkoutChime, 1f, 1f, 1, 0, 1f)
    }

    private fun onScan(barcode: String) {
        if (screen == Screen.CHECK) return
        if (screen != Screen.SHOPPING) {
            if (screen == Screen.RECEIPT) basket.clear()
            screen = Screen.SHOPPING
        }
        val item = BasketItem(++scanId, barcode)
        basket.add(0, item)
        sounds.play(scanChime, 1f, 1f, 1, 0, 1f)
        // Keep the result even if the item is temporarily removed and then restored.
        lifecycleScope.launch { item.product = lookUp(barcode) }
    }
}

fun money(pence: Int) = "£%d.%02d".format(pence / 100, pence % 100)

fun List<BasketItem>.totalPence() = sumOf { it.product?.pricePence ?: 0 }

@Composable
fun App(
    screen: Screen,
    scanId: Long,
    basket: List<BasketItem>,
    onStart: () -> Unit,
    onRemove: (BasketItem) -> Unit,
    onUndo: (BasketItem) -> Unit,
    onFinish: () -> Unit,
    onCheckDone: () -> Unit,
    onNewShop: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column {
            TopBar(count = if (screen == Screen.SHOPPING) basket.size else null)
            Crossfade(screen, Modifier.weight(1f), animationSpec = tween(180), label = "Screen") { page ->
                when (page) {
                    Screen.WELCOME -> Welcome(onStart)
                    Screen.SHOPPING -> Shopping(basket, scanId, onRemove, onUndo, onFinish)
                    Screen.CHECK -> RandomCheck(onCheckDone)
                    Screen.RECEIPT -> Receipt(basket, onNewShop)
                }
            }
        }
    }
}

@Composable
fun TopBar(count: Int?) {
    Row(
        Modifier.fillMaxWidth().background(Berry).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Tilsco", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text("Scan as you shop", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        }
        if (count != null) {
            Row(
                Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Default.ShoppingCart, "Basket", Modifier.size(18.dp), tint = Berry)
                Text("$count", color = Berry, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.Star, "Points", Modifier.size(19.dp), tint = Color(0xFFE99B00))
                Text("${count * 10}", color = Berry, fontWeight = FontWeight.Bold)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(4.dp).background(Mint))
}

@Composable
fun Welcome(onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("👋", fontSize = 72.sp)
        Text("Hi $SHOPPER!", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Berry)
        Spacer(Modifier.height(12.dp))
        Text("Scan a barcode to start shopping!", fontSize = 18.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp, 20.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFAA7600))) {
                Box(Modifier.fillMaxWidth().height(17.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFFFD338)))
            }
            Spacer(Modifier.width(8.dp))
            Text("Press the yellow button to scan!", fontWeight = FontWeight.Bold, color = Berry)
        }
        Spacer(Modifier.height(32.dp))
        BigButton("Start shopping", Berry, onStart)
    }
}

@Composable
fun Shopping(
    basket: List<BasketItem>,
    scanId: Long,
    onRemove: (BasketItem) -> Unit,
    onUndo: (BasketItem) -> Unit,
    onFinish: () -> Unit,
) {
    val list = rememberLazyListState()
    val latest = basket.firstOrNull()
    val loading = basket.any { it.product == null }
    var removed by remember { mutableStateOf<BasketItem?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(scanId) {
        if (latest?.id == scanId) {
            list.scrollToItem(0)
            val milestone = basket.size % 5 == 0
            feedback = if (milestone) "Amazing! You've scanned ${basket.size} items!" else "Added to basket"
            delay(if (milestone) 2200 else 1100)
            feedback = null
        }
    }
    LaunchedEffect(removed) {
        if (removed != null) {
            delay(4500)
            removed = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (latest == null) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Default.ShoppingCart, null, Modifier.size(72.dp), tint = Berry)
                Text("Your basket is empty", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Berry)
                Spacer(Modifier.height(8.dp))
                Text("Point the scanner at a barcode and press the yellow button!", textAlign = TextAlign.Center)
            }
        } else {
            val groups = basket.groupBy { it.barcode }
            LazyColumn(Modifier.weight(1f), state = list) {
                item(key = "latest-card") {
                    LatestCard(latest, if (latest.id == scanId) feedback else null)
                    Text("Your basket", Modifier.padding(start = 16.dp, top = 6.dp),
                        fontWeight = FontWeight.Bold, color = Berry, fontSize = 17.sp)
                }
                items(groups.values.toList(), key = { "row-${it.first().barcode}" }) { group ->
                    BasketRow(group, Modifier.animateItem(fadeInSpec = tween(180), placementSpec = tween(200))) {
                        // Keep the most recent scan in place when reducing a quantity.
                        removed = group.last()
                        onRemove(group.last())
                    }
                }
            }
        }
        removed?.let { item ->
            Row(Modifier.fillMaxWidth().background(Berry).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Removed ${item.product?.name ?: "one item"}", Modifier.weight(1f),
                    color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { onUndo(item); removed = null }) {
                    Text("Undo", color = Mint, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Lavender).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(if (loading) "Updating total…" else "Total", fontSize = 13.sp, color = Ink)
                AnimatedContent(basket.totalPence(), transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 4 }) togetherWith fadeOut(tween(150))
                }, label = "Basket total") { amount ->
                    Text(money(amount), fontSize = 24.sp, fontWeight = FontWeight.Black, color = Berry)
                }
            }
            Button(
                onClick = onFinish,
                enabled = basket.isNotEmpty() && !loading,
                colors = ButtonDefaults.buttonColors(containerColor = Raspberry),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            ) { Text("Finish & pay", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun LatestCard(item: BasketItem, feedback: String?) {
    val p = item.product
    val background by animateColorAsState(
        if (feedback != null) PaleMint else Lavender, tween(180), label = "Scan highlight"
    )
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp)
            .clip(RoundedCornerShape(16.dp)).background(background).padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (p == null) {
                CircularProgressIndicator(Modifier.size(36.dp), strokeWidth = 3.dp)
            } else {
                Text(p.emoji, fontSize = 36.sp)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(p?.name ?: "Looking it up…", fontSize = 18.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                p?.brand?.let {
                    Text(it, fontSize = 13.sp, lineHeight = 16.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (p != null) Text(money(p.pricePence), Modifier.padding(start = 6.dp),
                fontSize = 21.sp, fontWeight = FontWeight.Black, color = Berry)
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 26.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (feedback != null) {
                Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = DeepMint)
                Text(feedback, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DeepMint)
            } else {
                p?.country?.let { Chip("Barcode from $it") }
                p?.healthGrade?.let { Chip("Health score $it ${gradeDot(it)}") }
            }
        }
        if (p != null) {
            Column(Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(Color.White).padding(horizontal = 9.dp, vertical = 5.dp)) {
                Text("💡 Did you know?", color = Berry, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
                Text(p.fact, fontSize = 14.sp, lineHeight = 18.sp)
            }
        }
    }
}

fun gradeDot(grade: String) = when (grade) {
    "A", "B" -> "🟢"
    "C" -> "🟡"
    else -> "🟠"
}

@Composable
fun Chip(text: String) {
    Text(text, Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 6.dp, vertical = 2.dp),
        fontSize = 12.sp, lineHeight = 16.sp, color = Ink)
}

@Composable
fun BasketRow(group: List<BasketItem>, modifier: Modifier, removeOne: () -> Unit) {
    val product = group.firstNotNullOfOrNull { it.product }
    val name = product?.name ?: "Looking it up…"
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (product == null) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        else Text(product.emoji, fontSize = 22.sp)
        Spacer(Modifier.width(8.dp))
        Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (group.size > 1) Text("× ${group.size}", color = Berry, fontWeight = FontWeight.Bold)
        Text(if (group.any { it.product == null }) "…" else money(group.totalPence()),
            Modifier.padding(start = 10.dp), fontWeight = FontWeight.Bold)
        IconButton(onClick = removeOne, modifier = Modifier.semantics { contentDescription = "Remove one $name" }) {
            Box(Modifier.size(30.dp).background(Lavender, CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(14.dp, 2.dp).background(Berry, CircleShape))
            }
        }
    }
}

@Composable
fun RandomCheck(onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("🕵️", fontSize = 80.sp)
        Text("Time for a supermarket spot check!", textAlign = TextAlign.Center, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black, color = Berry)
        Spacer(Modifier.height(12.dp))
        Text(
            "A helper is on the way to check your shopping.\nPlease wait here!",
            fontSize = 18.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        BigButton("All checked!", Berry, onDone)
    }
}

@Composable
fun Receipt(itemsPaid: List<BasketItem>, onNewShop: () -> Unit) {
    val basket = remember { itemsPaid.toList() }
    val points = remember { Animatable(0f) }
    LaunchedEffect(Unit) { points.animateTo(basket.size * 10f, tween(850)) }
    Box(Modifier.fillMaxSize()) {
        ReceiptDetails(basket, points.value.toInt(), onNewShop)
        Confetti()
    }
}

@Composable
private fun Confetti() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(1450, easing = LinearEasing)) }
    val colours = listOf(Berry, Raspberry, Color(0xFFFFBD12), Mint)
    Canvas(Modifier.fillMaxSize().clip(androidx.compose.ui.graphics.RectangleShape)) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        repeat(42) { i ->
            val x = size.width * ((i * 37 % 101) / 100f) + 24.dp.toPx() * kotlin.math.sin(i + t * 7)
            val y = size.height * (t * (0.6f + i % 5 * 0.08f) + 0.35f * t * t - i % 7 * 0.06f)
            val centre = Offset(x, y)
            rotate(i * 31f + 440f * t, centre) {
                drawRect(colours[i % colours.size], centre, Size(5.dp.toPx(), 9.dp.toPx()), alpha = 1f - t * t)
            }
        }
    }
}

@Composable
private fun ReceiptDetails(basket: List<BasketItem>, points: Int, onNewShop: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("✅ Paid!", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Berry)
        Text("Thank you for shopping at Tilsco, $SHOPPER!", textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Lavender).padding(12.dp),
        ) {
            items(basket.reversed().groupBy { it.barcode }.values.toList()) { group ->
                val item = group.first()
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Text(
                        item.product?.name ?: item.barcode, Modifier.weight(1f),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (group.size > 1) Text("× ${group.size}  ", fontSize = 14.sp)
                    Text(
                        money(group.totalPence()),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 14.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Total  ${money(basket.totalPence())}", fontSize = 24.sp, fontWeight = FontWeight.Black)
        Box(
            Modifier.padding(vertical = 6.dp).clip(CircleShape).background(Gold).padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text("⭐ You earned $points $SHOPPER Points!", fontWeight = FontWeight.Bold, color = Berry)
        }
        BigButton("Start a new shop", Berry, onNewShop)
    }
}

@Composable
fun BigButton(text: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}
