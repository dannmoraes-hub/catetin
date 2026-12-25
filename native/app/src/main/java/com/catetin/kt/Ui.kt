package com.catetin.kt

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val Forest = Color(0xFF0C2B22)
val Lime = Color(0xFFC9F25C)
val Mint = Color(0xFF6FDCB0)

data class Extra(val income: Color, val expense: Color, val muted: Color, val warnBg: Color, val badBg: Color, val okBg: Color, val soft: Color)

private val LightExtra = Extra(Color(0xFF006B00), Color(0xFFB92B2B), Color(0xFF56655E), Color(0xFFFFF1D0), Color(0xFFFDE7E5), Color(0xFFE3F4DF), Color(0xFFE4F1EA))
private val DarkExtra = Extra(Color(0xFF62D162), Color(0xFFFF9A9A), Color(0xFF9DB0A7), Color(0xFF35290D), Color(0xFF391C1C), Color(0xFF14301B), Color(0xFF1A2F27))
val LocalExtra = staticCompositionLocalOf { LightExtra }
val extra: Extra @Composable get() = LocalExtra.current

@Composable
fun CatetinTheme(dark: Boolean?, content: @Composable () -> Unit) {
    val isDark = dark ?: isSystemInDarkTheme()
    val colors = if (isDark) darkColorScheme(
        primary = Mint, onPrimary = Color(0xFF06231A), background = Color(0xFF0A110E), onBackground = Color(0xFFEAF2EE),
        surface = Color(0xFF121C18), onSurface = Color(0xFFEAF2EE), surfaceVariant = Color(0xFF1A2F27), onSurfaceVariant = Color(0xFF9DB0A7),
        secondaryContainer = Color(0xFF1A2F27), onSecondaryContainer = Mint, outline = Color(0xFF3A4F45),
        surfaceContainer = Color(0xFF14201B), surfaceContainerLow = Color(0xFF14201B), surfaceContainerHigh = Color(0xFF1D2C26),
    ) else lightColorScheme(
        primary = Color(0xFF0F6B4F), onPrimary = Color.White, background = Color(0xFFF4F5EF), onBackground = Color(0xFF12201B),
        surface = Color.White, onSurface = Color(0xFF12201B), surfaceVariant = Color(0xFFE4F1EA), onSurfaceVariant = Color(0xFF56655E),
        secondaryContainer = Color(0xFFE4F1EA), onSecondaryContainer = Color(0xFF0F6B4F), outline = Color(0xFFBCC5BC),
        surfaceContainer = Color.White, surfaceContainerLow = Color.White, surfaceContainerHigh = Color(0xFFF4F6F2),
    )
    val view = LocalView.current
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }
    CompositionLocalProvider(LocalExtra provides if (isDark) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}

@Composable
fun Logo(size: Int) {
    Canvas(Modifier.size(size.dp)) {
        val u = this.size.width / 24f
        drawCircle(Lime, 3 * u, Offset(12 * u, 4.6f * u))
        fun line(from: Float, to: Float, y: Float, color: Color) =
            drawLine(color, Offset(from * u, y * u), Offset(to * u, y * u), 3 * u, StrokeCap.Round)
        line(4f, 20f, 11.5f, Mint)
        line(7f, 17f, 16.2f, Color(0xFF9BE88A))
        line(10f, 14f, 20.9f, Lime)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surface, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = color, shadowElevation = 1.dp) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun Title(text: String) = Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = extra.muted, fontSize = 14.sp)

@Composable
fun Bar(fraction: Float, color: Color = MaterialTheme.colorScheme.primary) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)).background(extra.soft)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(color))
    }
}

fun categoryIcon(id: String): ImageVector = when (id) {
    "makan" -> Icons.Default.Restaurant
    "transport" -> Icons.Default.DirectionsBus
    "belanja" -> Icons.Default.ShoppingBag
    "tagihan" -> Icons.Default.Receipt
    "hiburan" -> Icons.Default.PlayArrow
    "sehat" -> Icons.Default.Add
    "didik" -> Icons.Default.School
    "tabung" -> Icons.Default.Savings
    "gaji" -> Icons.Default.Wallet
    else -> Icons.AutoMirrored.Filled.List
}

@Composable
fun CategoryBadge(id: String) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(extra.soft), contentAlignment = Alignment.Center) {
        Icon(categoryIcon(id), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun TxRow(data: AppData, t: Tx, showDate: Boolean, onClick: () -> Unit) {
    val big = t.type == "out" && t.amount >= data.big
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (big) extra.warnBg else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = if (big) 10.dp else 2.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryBadge(t.cat)
        Column(Modifier.weight(1f)) {
            Text((data.cats.find { it.id == t.cat }?.name ?: "(tanpa kategori)") + if (big) "  · BESAR" else "", fontWeight = FontWeight.Bold)
            val sub = listOf(if (showDate) dayName(t.date) else "", t.note).filter { it.isNotEmpty() }.joinToString(" · ")
            if (sub.isNotEmpty()) Muted(sub)
        }
        Text((if (t.type == "in") "+" else "-") + rp(t.amount), color = if (t.type == "in") extra.income else extra.expense, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Choice(label: String, value: String, options: List<Pair<String, String>>, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Muted(label)
        Box {
            OutlinedButton({ open = true }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text(options.find { it.first == value }?.second ?: "Pilih", Modifier.weight(1f), maxLines = 1)
                Icon(Icons.Default.ArrowDropDown, null)
            }
            DropdownMenu(open, { open = false }) {
                options.forEach { (id, text) -> DropdownMenuItem({ Text(text) }, { open = false; onPick(id) }) }
            }
        }
    }
}

@Composable
fun Confirm(title: String, text: String, yes: String, destructive: Boolean, onDismiss: () -> Unit, onYes: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            Button(
                { onDismiss(); onYes() },
                colors = if (destructive) ButtonDefaults.buttonColors(containerColor = Color(0xFFB92B2B), contentColor = Color.White)
                else ButtonDefaults.buttonColors(),
            ) { Text(yes) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}
