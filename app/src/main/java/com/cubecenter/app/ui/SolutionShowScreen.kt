package com.cubecenter.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubecenter.app.model.CubeColor
import com.cubecenter.app.model.Face
import com.cubecenter.app.model.RubikCube
import com.cubecenter.app.ui.theme.DarkBackground
import com.cubecenter.app.ui.theme.DarkSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cozum Soleni: videodaki gibi ic ice halkalar + renkli noktalar.
 * Her yuz bir halka; yuzun 8 kenar/kose karesi halka uzerinde nokta,
 * merkez halkanin ortasinda kucuk nokta olarak gosterilir.
 * Hamle sirasinda ilgili halka turuncu yanar, noktalari doner;
 * alttaki kup de ayni hamleyi senkron oynatir.
 */
@Composable
fun SolutionShowScreen(
    startCube: RubikCube,
    moves: List<String>,
    onBack: () -> Unit
) {
    var step by remember { mutableStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var speed by remember { mutableStateOf(1f) } // 0.5 / 1 / 2
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // Gosterilen kup: baslangica step kadar hamle uygulanmis hali.
    val shownCube = remember(step) {
        var cube = startCube
        for (i in 0 until step) cube = cube.makeMove(moves[i])
        cube
    }
    val currentMove = moves.getOrNull(step)
    val finished = step >= moves.size

    LaunchedEffect(playing, step, speed) {
        if (!playing || finished) return@LaunchedEffect
        val move = moves[step]
        val base = if (move.contains("2")) 1350 else 900
        progress.snapTo(0f)
        progress.animateTo(1f, tween((base / speed).toInt()))
        delay((250 / speed).toLong())
        if (playing) step += 1
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = onBack) { Text("< Geri") }
            Text(
                "🎪 Çözüm Şöleni",
                color = Color.White, fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(80.dp))
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            when {
                finished -> "🎉 Küp çözüldü! Renkler kendi grubunda toplandı."
                currentMove != null -> "Hamle ${step + 1}/${moves.size}: $currentMove"
                else -> ""
            },
            color = Color.White, fontSize = 16.sp
        )

        // Halkalar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.2f)
                .background(DarkSurface, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            RingsView(
                cube = shownCube,
                activeFace = currentMove?.firstOrNull()?.let { faceOf(it) },
                move = currentMove,
                progress = if (finished) 0f else progress.value,
                finished = finished
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Kup senkron doner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(DarkSurface, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Cube3DView(
                faces = shownCube.faces,
                onSquareClick = { _, _ -> },
                animatingMove = if (finished) null else currentMove,
                animationProgress = progress.value,
                focusFace = null
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = {
                scope.launch {
                    playing = false
                    progress.snapTo(0f)
                    step = 0
                }
            }) { Text("↺ Baştan") }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
                onClick = { playing = !playing },
                enabled = !finished
            ) { Text(if (playing) "⏸ Duraklat" else "▶ Oynat") }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                "$step / ${moves.size}",
                color = Color.White, fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Hız: ", color = Color.White, fontSize = 15.sp)
            listOf(0.5f to "Yavaş", 1f to "Normal", 2f to "Hızlı").forEach { (value, label) ->
                val selected = speed == value
                Button(
                    onClick = { speed = value },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) Color(0xFFFF8F00)
                        else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) { Text(label) }
            }
        }
    }
}

private fun faceOf(letter: Char): Face = when (letter) {
    'U' -> Face.U; 'D' -> Face.D; 'L' -> Face.L
    'R' -> Face.R; 'F' -> Face.F; else -> Face.B
}

@Composable
private fun RingsView(
    cube: RubikCube,
    activeFace: Face?,
    move: String?,
    progress: Float,
    finished: Boolean
) {
    val faces = listOf(Face.U, Face.F, Face.R, Face.B, Face.L, Face.D)
    Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = minOf(size.width, size.height) / 2f - 14f
        val ringGap = maxRadius / faces.size

        // Hamle yonu: ' ters, 2 yarim tur
        val direction = when {
            move == null -> 0f
            move.endsWith("'") -> -1f
            else -> 1f
        }
        val turnDegrees = when {
            move == null -> 0f
            move.contains("2") -> 180f
            else -> 90f
        }

        faces.forEachIndexed { ringIndex, face ->
            val radius = maxRadius - ringIndex * ringGap
            val isActive = face == activeFace && !finished
            // Halka cizgisi: aktifse turuncu ve kalin
            drawCircle(
                color = when {
                    finished -> Color(0xFF81C784)
                    isActive -> Color(0xFFFF8F00)
                    else -> Color(0xFF546E7A)
                },
                radius = radius,
                center = center,
                style = Stroke(width = if (isActive) 7f else 3f)
            )
            val stickers = cube.faces[face] ?: Array(9) { CubeColor.GRAY }
            // 8 dis kare halka uzerinde; aktif halkada noktalar doner
            val outerIndices = listOf(0, 1, 2, 5, 8, 7, 6, 3)
            val rotation = if (isActive) direction * turnDegrees * progress else 0f
            outerIndices.forEachIndexed { position, stickerIndex ->
                val angleDeg = -90f + position * 45f + rotation
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val dotCenter = Offset(
                    center.x + (radius * cos(angleRad)).toFloat(),
                    center.y + (radius * sin(angleRad)).toFloat()
                )
                val dotRadius = ringGap * 0.34f
                drawCircle(
                    color = Color.Black,
                    radius = dotRadius + 2f,
                    center = dotCenter
                )
                drawCircle(
                    color = stickers[stickerIndex].toComposeColor(),
                    radius = dotRadius,
                    center = dotCenter
                )
            }
            // Merkez karesi: halkanin ust noktasinin icinde kucuk isaret
            val centerAngle = Math.toRadians(-90.0)
            val markerCenter = Offset(
                center.x + ((radius - ringGap * 0.55f) * cos(centerAngle)).toFloat(),
                center.y + ((radius - ringGap * 0.55f) * sin(centerAngle)).toFloat()
            )
            drawCircle(
                color = stickers[4].toComposeColor(),
                radius = ringGap * 0.16f,
                center = markerCenter
            )
        }
    }
}
