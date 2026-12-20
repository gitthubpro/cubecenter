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
// Her daire bir eksenin hamlelerinde doner ve o eksene komsu dort
// yuzun kumeleri dairenin ustundedir:
//   ust daire (U/D ekseni): L, B, R, F kumeleri
//   sol daire (R/L ekseni): L, U, F, D kumeleri
//   sag daire (F/B ekseni): B, U, R, D kumeleri
private fun groupOf(move: String?): Int = when (move?.firstOrNull()) {
    'U', 'D' -> 0
    'R', 'L' -> 1
    else -> 2 // F, B
}

@Composable
private fun CirclesView(
    cube: RubikCube,
    move: String?,
    progress: Float
) {
    // Permutasyon etiket sirasi (CubeSolver): U, R, F, D, L, B
    val permFaces = listOf(Face.U, Face.R, Face.F, Face.D, Face.L, Face.B)

    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        val w = size.width
        val h = size.height
        val unit = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f
        // Uc daire grubunun merkezleri (eskenar ucgen, yonca duzeni)
        val centers = listOf(
            Offset(cx, cy - unit * 0.190f),            // ust
            Offset(cx - unit * 0.165f, cy + unit * 0.095f), // sol alt
            Offset(cx + unit * 0.165f, cy + unit * 0.095f)  // sag alt
        )
        val radius = unit * 0.290f
        val ringGap = unit * 0.026f
        val dotSpacing = ringGap // izgara satirlari halkalarla hizali
        val activeGroup = if (move == null) -1 else groupOf(move)

        // Iki dairenin kesisim noktalari: [dis, ic]
        fun intersections(a: Offset, b: Offset): Pair<Offset, Offset> {
            val mx = (a.x + b.x) / 2f
            val my = (a.y + b.y) / 2f
            val dx = b.x - a.x
            val dy = b.y - a.y
            val d = hypot(dx, dy)
            val hh = kotlin.math.sqrt(
                maxOf(0f, radius * radius - (d / 2f) * (d / 2f))
            )
            val px = -dy / d * hh
            val py = dx / d * hh
            val p1 = Offset(mx + px, my + py)
            val p2 = Offset(mx - px, my - py)
            // Dis nokta: ucgen merkezinden uzak olan
            val d1 = hypot(p1.x - cx, p1.y - cy)
            val d2 = hypot(p2.x - cx, p2.y - cy)
            return if (d1 > d2) p1 to p2 else p2 to p1
        }

        // Kume merkezleri tam kesisim noktalarinda (videodaki gibi):
        // L sol ust dis, B sag ust dis, F ic sol, R ic sag,
        // U merkez ust ic, D alt dis.
        val tl = intersections(centers[0], centers[1])
        val tr = intersections(centers[0], centers[2])
        val lr = intersections(centers[1], centers[2])
        val clusterCenter = mapOf(
            Face.L to tl.first,
            Face.B to tr.first,
            Face.F to tr.second,
            Face.R to tl.second,
            Face.U to lr.second,
            Face.D to lr.first
        )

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

        // Bir karenin (yuz + indeks) kume icindeki noktasi:
        // kume merkezi kesisimde, 3x3 izgara halka araligiyla.
        fun slotPos(face: Face, index: Int): Offset {
            val c = clusterCenter.getValue(face)
            val col = index % 3 - 1
            val row = index / 3 - 1
            return Offset(
                c.x + col * dotSpacing,
                c.y + row * dotSpacing
            )
        }

        // Yumusak basla-bitir (ease in-out)
        val t = progress.coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)

        val perm = if (move != null) CubeSolver.movePermutation(move)
            else IntArray(54) { it }
        val moveFace = when (move?.firstOrNull()) {
            'U' -> Face.U; 'D' -> Face.D; 'F' -> Face.F
            'B' -> Face.B; 'R' -> Face.R; 'L' -> Face.L
            else -> null
        }
        val pivot = if (activeGroup >= 0) centers[activeGroup]
            else Offset(cx, cy)
        val twoPi = (2 * Math.PI).toFloat()

        for (dest in 0 until 54) {
            val src = perm[dest]
            val srcFace = permFaces[src / 9]
            val srcIndex = src % 9
            val destFace = permFaces[dest / 9]
            val destIndex = dest % 9
            val color = (cube.faces[srcFace] ?: Array(9) { CubeColor.GRAY })[srcIndex]

            val from = slotPos(srcFace, srcIndex)
            val to = slotPos(destFace, destIndex)
            val pos = when {
                src == dest || eased == 0f -> from
                srcFace == moveFace -> {
                    // Donen yuzun noktalari kendi kume merkezi
                    // etrafinda doner, kume dagilmaz.
                    val c = clusterCenter.getValue(srcFace)
                    val a1 = atan2(from.y - c.y, from.x - c.x)
                    val a2 = atan2(to.y - c.y, to.x - c.x)
                    var diff = a2 - a1
                    while (diff > Math.PI) diff -= twoPi
                    while (diff < -Math.PI) diff += twoPi
                    val r = hypot(from.x - c.x, from.y - c.y)
                    val angle = a1 + diff * eased
                    Offset(c.x + r * cos(angle), c.y + r * sin(angle))
                }
                else -> {
                    // Komsu yuz noktalari aktif dairenin halkasi
                    // boyunca yay cizerek ilerler; yaricap yolun
                    // ortasinda halkaya cekilir, nokta halka
                    // disina cikmaz.
                    val a1 = atan2(from.y - pivot.y, from.x - pivot.x)
                    val a2 = atan2(to.y - pivot.y, to.x - pivot.x)
                    var diff = a2 - a1
                    while (diff > Math.PI) diff -= twoPi
                    while (diff < -Math.PI) diff += twoPi
                    // Tum noktalar ayni yonde donsun: U/R/F pozitif,
                    // D/L/B negatif, ters hamlede yon degisir. Boylece
                    // dis yaydan gecen noktalar kisa yoldan merkeze
                    // dalmaz, halka boyunca seyahat eder.
                    val baseDir = when (moveFace) {
                        Face.U, Face.R, Face.F -> 1f
                        else -> -1f
                    }
                    val dir = if (move?.contains('\'') == true) -baseDir else baseDir
                    if (diff * dir < 0f) diff += dir * twoPi
                    val r1 = hypot(from.x - pivot.x, from.y - pivot.y)
                    val r2 = hypot(to.x - pivot.x, to.y - pivot.y)
                    val rLerp = r1 + (r2 - r1) * eased
                    val pull = sin(Math.PI.toFloat() * eased) * 0.75f
                    // En yakin halka yaricapi
                    val ringR = radius - kotlin.math.round(
                        (radius - rLerp) / ringGap
                    ) * ringGap
                    val r = rLerp + (ringR - rLerp) * pull
                    val angle = a1 + diff * eased
                    Offset(
                        pivot.x + r * cos(angle),
                        pivot.y + r * sin(angle)
                    )
                }
            }
            val moving = src != dest && eased > 0f && eased < 1f
            val dotRadius = unit * 0.0115f
            drawCircle(
                color = if (moving) Color.White else Color(0xFF102027),
                radius = dotRadius + 1.2f,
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
