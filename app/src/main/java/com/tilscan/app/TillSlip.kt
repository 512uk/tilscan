package com.tilscan.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor

enum class PaymentMethod { CASH, CONTACTLESS }

private val Paper = Color(0xFFFFFEF8)
private val Print = Color(0xFF252522)

@Composable
internal fun TillSlip(basket: List<BasketItem>, method: PaymentMethod, points: Int, modifier: Modifier) {
    val time = remember { ZonedDateTime.now() }
    val stamp = remember { time.format(DateTimeFormatter.ofPattern("dd/MM/yyyy  HH:mm", Locale.UK)) }
    val reference = remember { time.toEpochSecond().toString().padStart(10, '0').takeLast(10) }
    val lines = remember(basket) {
        basket.asReversed().groupBy { it.barcode to it.product?.pricePence }.values.toList()
    }
    val total = money(basket.totalPence())
    ProvideTextStyle(TextStyle(color = Print, fontFamily = FontFamily.Monospace, fontSize = 14.sp,
        lineHeight = 18.sp, textAlign = TextAlign.Start)) {
        LazyColumn(
            modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                PaperSection {
                    Spacer(Modifier.height(12.dp))
                    Text("TILSCO", fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black,
                        fontSize = 29.sp, lineHeight = 32.sp, letterSpacing = 4.sp)
                    Text("SUPERMARKET", fontSize = 12.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(8.dp))
                    PrintLine(stamp, "TILL 01")
                    Rule()
                }
            }
            items(lines) { group ->
                PaperSection {
                    val item = group.first()
                    PrintLine(item.product?.name?.uppercase(Locale.UK) ?: item.barcode, money(group.totalPence()))
                    if (group.size > 1) {
                        Text("  ${group.size} x ${money(item.product?.pricePence ?: 0)}",
                            Modifier.fillMaxWidth(), fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(3.dp))
                }
            }
            item {
                PaperSection {
                    Rule()
                    PrintLine("TOTAL", total, bold = true)
                    PrintLine(method.name, total)
                    PrintLine("ITEMS", basket.size.toString())
                    Rule()
                    PrintLine("TILSCO POINTS EARNED", "+$points")
                    Spacer(Modifier.height(8.dp))
                    Text("Thank you for shopping!", textAlign = TextAlign.Center)
                    Text("PRETEND PURCHASE", fontSize = 11.sp, letterSpacing = 1.sp)
                    Spacer(Modifier.height(10.dp))
                    ReceiptBarcode(reference)
                    Text(reference, fontSize = 12.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(8.dp))
                }
                TornEdge()
            }
        }
    }
}

@Composable
private fun PaperSection(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.widthIn(max = 400.dp).fillMaxWidth().background(Paper).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, content = content)
}

@Composable
private fun PrintLine(label: String, value: String, bold: Boolean = false) {
    val style = if (bold) TextStyle(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
        else TextStyle.Default
    ProvideTextStyle(style) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, Modifier.weight(1f))
            Text(value)
        }
    }
}

@Composable
private fun Rule() {
    Canvas(Modifier.fillMaxWidth().padding(vertical = 7.dp).height(1.dp)) {
        val step = 7.dp.toPx()
        repeat((size.width / step).toInt()) { i ->
            drawRect(Print, Offset(i * step, 0f), Size(step * .65f, size.height))
        }
    }
}

@Composable
private fun TornEdge() {
    Canvas(Modifier.widthIn(max = 400.dp).fillMaxWidth().height(6.dp)) {
        val step = size.width / 36
        val edge = Path().apply {
            moveTo(0f, 0f)
            repeat(36) { i ->
                lineTo((i + .5f) * step, size.height)
                lineTo((i + 1) * step, 0f)
            }
            close()
        }
        drawPath(edge, Paper)
    }
}

// Interleaved 2 of 5 encodes each pair as alternating bars and spaces.
@Composable
private fun ReceiptBarcode(reference: String) {
    val widths = remember(reference) {
        val patterns = listOf("11331", "31113", "13113", "33111", "11313",
            "31311", "13311", "11133", "31131", "13131")
        buildList {
            addAll(listOf(1, 1, 1, 1))
            for ((a, b) in reference.chunked(2).map { it[0] to it[1] }) {
                repeat(5) { i ->
                    add(patterns[a.digitToInt()][i].digitToInt())
                    add(patterns[b.digitToInt()][i].digitToInt())
                }
            }
            addAll(listOf(3, 1, 1))
        }
    }
    Canvas(Modifier.width(234.dp).height(36.dp)) {
        val unit = floor(size.width / (widths.sum() + 20))
        var x = floor((size.width - widths.sum() * unit) / 2)
        widths.forEachIndexed { i, width ->
            if (i % 2 == 0) drawRect(Print, Offset(x, 0f), Size(width * unit, size.height))
            x += width * unit
        }
    }
}
