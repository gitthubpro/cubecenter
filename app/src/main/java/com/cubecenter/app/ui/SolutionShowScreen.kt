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
import com.cubecenter.app.model.CubeSolver
import com.cubecenter.app.model.Face
import com.cubecenter.app.model.RubikCube
import com.cubecenter.app.ui.theme.DarkBackground
import com.cubecenter.app.ui.theme.DarkSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Cozum Soleni: videodaki tasarim.
 * Koyu zemin ustunde uc buyuk kesissen daire grubu (ustte bir,
 * sol altta bir, sag altta bir); her grup 3 ic ice ince halkadan olusur.
 * Alti yuzun 9'ar noktasi (3x3 mini izgara) dairelerin kesisim
 * bolgelerinde durur. Her hamlede ilgili daire grubu turuncu yanar,
 * noktalar o daire boyunca yumusakca kayarak yeni yerlerine gider;
 * alttaki kup senkron doner. Sonda her kume tek renk olur.
 */
@Composable
fun SolutionShowScreen(
    startCube: RubikCube,
    moves: List<String>,
    onBack: () -> Unit
) {
    var step by remember { mutableStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var speed by remember { mutableStateOf(0.5f) } // varsayilan yavas: 0.5 / 1 / 2
    var singleStep by remember { mutableStateOf(0) }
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

    // Her hamle tek tek, yavas ve yumusak oynar; aralarinda bekleme olur.
    LaunchedEffect(playing, step, speed, singleStep) {
        if (finished || (!playing && singleStep == 0)) return@LaunchedEffect
        val move = moves[step]
        val base = if (move.contains("2")) 3200 else 2400
        progress.snapTo(0f)
        progress.animateTo(1f, tween((base / speed).toInt()))
        delay((800 / speed).toLong()) // hamleler arasi bekleme, goz takip edebilsin
        step += 1
        progress.snapTo(0f)
        if (singleStep > 0) singleStep = 0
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

        // Uc daire grubu (videodaki koyu zemin)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.2f)
                .background(Color(0xFF263238), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            CirclesView(
                cube = shownCube,
                move = if (finished) null else currentMove,
                progress = if (finished) 0f else progress.value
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
            Button(
                onClick = { playing = false; singleStep += 1 },
                enabled = !finished
            ) { Text("⏭ Tek adım") }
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

// Daire gruplari: 0 = ust, 1 = sol alt, 2 = sag alt.
// Hamle yuzune gore hangi grubun turuncu yanacagi:
private fun groupOf(move: String?): Int = when (move?.firstOrNull()) {
    'U', 'D' -> 0
    'F', 'B' -> 1
    else -> 2 // R, L
}

@Composable
private fun CirclesView(
    cube: RubikCube,
    move: String?,
    progress: Float
) {
    // Permutasyon etiket sirasi (CubeSolver): U, R, F, D, L, B
    val permFaces = listOf(Face.U, Face.R, Face.F, Face.D, Face.L, Face.B)
    // Kumelerin kesisim bolgelerindeki yerleri (videodaki gibi):
    // L sol ust, B sag ust, U merkez ust, F merkez sol-alt,
    // R merkez sag-alt, D alt kesisim. (x, y) oranlari.
    val clusterPos = mapOf(
        Face.L to (0.285f to 0.385f),
        Face.B to (0.715f to 0.385f),
        Face.U to (0.50f to 0.445f),
        Face.F to (0.415f to 0.575f),
        Face.R to (0.585f to 0.575f),
        Face.D to (0.50f to 0.775f)
    )

    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        val w = size.width
        val h = size.height
        val unit = minOf(w, h)
        // Uc daire grubunun merkezleri (yonca duzeni)
        val centers = listOf(
            Offset(w * 0.50f, h * 0.335f), // ust
            Offset(w * 0.325f, h * 0.625f), // sol alt
            Offset(w * 0.675f, h * 0.625f)  // sag alt
        )
        val radius = unit * 0.295f
        val ringGap = unit * 0.028f
        val dotSpacing = unit * 0.030f
        val activeGroup = if (move == null) -1 else groupOf(move)

        // Daire gruplari: her biri 3 ic ice ince halka.
        // Aktif grubun dis halkasi turuncu ve kalin yanar.
        centers.forEachIndexed { group, center ->
            for (ring in 0..2) {
                val isActiveOuter = group == activeGroup && ring == 0
                drawCircle(
                    color = if (isActiveOuter) Color(0xFFFF9800)
                    else Color(0xFFB0BEC5),
                    radius = radius - ring * ringGap,
                    center = center,
                    style = Stroke(width = if (isActiveOuter) 5f else 2f)
                )
            }
        }

        // Bir karenin (yuz + indeks) kume icindeki noktasi.
        fun slotPos(face: Face, index: Int): Offset {
            val (cx, cy) = clusterPos.getValue(face)
            val col = index % 3 - 1
            val row = index / 3 - 1
            return Offset(
                w * cx + col * dotSpacing,
                h * cy + row * dotSpacing
            )
        }

        // Yumusak basla-bitir (ease in-out)
        val t = progress.coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)

        // Her nokta hamleden onceki yerinden sonraki yerine,
        // aktif dairenin merkezi etrafinda yay cizerek kayar.
        val perm = if (move != null) CubeSolver.movePermutation(move)
            else IntArray(54) { it }
        val pivot = if (activeGroup >= 0) centers[activeGroup]
            else Offset(w / 2f, h / 2f)
        for (dest in 0 until 54) {
            val src = perm[dest]
            val srcFace = permFaces[src / 9]
            val srcIndex = src % 9
            val destFace = permFaces[dest / 9]
            val destIndex = dest % 9
            val color = (cube.faces[srcFace] ?: Array(9) { CubeColor.GRAY })[srcIndex]

            val from = slotPos(srcFace, srcIndex)
            val to = slotPos(destFace, destIndex)
            val pos = if (src == dest || eased == 0f) {
                from
            } else {
                // Pivot etrafinda aci + yaricap ara degeri: nokta
                // daire boyunca donerek ilerler, isinlanma olmaz.
                val a1 = atan2(from.y - pivot.y, from.x - pivot.x)
                val a2 = atan2(to.y - pivot.y, to.x - pivot.x)
                var diff = a2 - a1
                val twoPi = (2 * Math.PI).toFloat()
                while (diff > Math.PI) diff -= twoPi
                while (diff < -Math.PI) diff += twoPi
                val r1 = hypot(from.x - pivot.x, from.y - pivot.y)
                val r2 = hypot(to.x - pivot.x, to.y - pivot.y)
                val angle = a1 + diff * eased
                val r = r1 + (r2 - r1) * eased
                Offset(
                    pivot.x + r * cos(angle),
                    pivot.y + r * sin(angle)
                )
            }
            val moving = src != dest && eased > 0f && eased < 1f
            val dotRadius = unit * if (moving) 0.0135f else 0.0115f
            drawCircle(
                color = if (moving) Color.White else Color(0xFF102027),
                radius = dotRadius + 1.5f,
                center = pos
            )
            drawCircle(
                color = color.toComposeColor(),
                radius = dotRadius,
                center = pos
            )
        }
    }
}
