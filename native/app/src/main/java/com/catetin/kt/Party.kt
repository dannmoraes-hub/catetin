package com.catetin.kt

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.random.Random

private class Piece(val x: Float, val delay: Float, val speed: Float, val drift: Float, val spin: Float, val color: Color)

@Composable
fun Party(name: String, amount: Long, close: () -> Unit) {
    val pieces = remember {
        val colors = listOf(Lime, Mint, Color(0xFFFFCB6B), Color(0xFFFF8A80), Color(0xFF8EC5FF))
        List(120) {
            Piece(Random.nextFloat(), Random.nextFloat() * .7f, 1.8f + Random.nextFloat() * 1.4f, Random.nextFloat() * 2 - 1,
                Random.nextFloat() * 1800 - 900, colors[it % colors.size])
        }
    }
    val time = remember { Animatable(0f) }
    val pop = remember { Animatable(.4f) }
    LaunchedEffect(Unit) { time.animateTo(4f, tween(4000, easing = LinearEasing)) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = .45f, stiffness = 300f)) }
    val wiggle by rememberInfiniteTransition(label = "wiggle").animateFloat(
        -14f, 14f, infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "angle",
    )

    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(onClick = close), contentAlignment = Alignment.Center) {
            Surface(
                Modifier.padding(32.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("\uD83C\uDF89", fontSize = 60.sp, modifier = Modifier.graphicsLayer { rotationZ = wiggle })
                    Text("Yeay, kebeli!", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("$name resmi kamu beli seharga ${rp(amount)}.", textAlign = TextAlign.Center)
                    Button(close, Modifier.fillMaxWidth()) { Text("Mantap") }
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                pieces.forEach { p ->
                    val k = (time.value - p.delay) / p.speed
                    if (k in 0f..1f) {
                        val at = Offset(p.x * size.width + p.drift * k * 240f, k * (size.height + 60f) - 30f)
                        rotate(p.spin * k, at) { drawRect(p.color, at, Size(9.dp.toPx(), 15.dp.toPx())) }
                    }
                }
            }
        }
    }
}
