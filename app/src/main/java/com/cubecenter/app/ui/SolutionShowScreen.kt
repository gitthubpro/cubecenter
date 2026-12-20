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
import kotlin.math.sqrt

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

// Daire gruplari: 0 = ust (U/D ekseni), 1 = sol alt (R/L ekseni),
// 2 = sag alt (F/B ekseni). Her grup 3 ic ice ince halkadan olusur.
//
// KESIN KURAL: Her noktanin konumu kutupsaldir. Bir yuzun kumesi, o
// yuzun iki dairesinin kesisiminde durur; kumenin 9 noktasi, iki
// dairenin 3'er halkasinin kesisim noktalaridir. Yani her nokta
// tanim geregi iki halkanin da tam ustundedir.
// Hamlede etkilenen nokta, aktif dairenin merkezi etrafinda SABIT
// yaricapla (kendi halkasinin yaricapi) sadece aci degistirerek
// doner; boylece nokta halkasinin cizgisini takip eder, halka
// disina savrulmaz. Dogrusal interpolasyon (lerp) yoktur.
// Halka indisleri, hamle permutasyonu halka indislerini koruyacak
// sekilde secilmistir; nokta hamle sonunda yeni kumesindeki yerine
// tam oturur.
private fun groupOf(move: String?): Int = when (move?.firstOrNull()) {
    'U', 'D' -> 0
    'R', 'L' -> 1
    else -> 2 // F, B
}

// Yuz sirasi (permFaces): U, R, F, D, L, B.
// Her yuzun kumesini olusturan iki daire:
private val faceCircles = arrayOf(
    intArrayOf(1, 2), // U: sol + sag
    intArrayOf(0, 2), // R: ust + sag
    intArrayOf(0, 1), // F: ust + sol
    intArrayOf(1, 2), // D: sol + sag
    intArrayOf(0, 2), // L: ust + sag
    intArrayOf(0, 1)  // B: ust + sol
)

// Her karenin iki halka indisi (0,1,2). Secim, her hamlede yana
// gecen noktalarin halka indisini koruyacak sekilde dogrulanmistir.
private fun ringIndices(face: Int, index: Int): Pair<Int, Int> {
    val row = index / 3
    val col = index % 3
    return when (face) {
        0 -> row to col            // U
        1 -> col to row            // R
        2 -> col to row            // F
        3 -> row to (2 - col)      // D
        4 -> col to (2 - row)      // L
        else -> col to (2 - row)   // B
    }
}

// Hamlede noktalarin daire etrafinda donus yonu (ekran acisi,
// saat yonu pozitif). Ters hamlede yon degisir.
private fun moveDirection(move: String?): Float {
    val base = when (move?.firstOrNull()) {
        'U', 'R', 'B' -> 1f
        else -> -1f // D, L, F
    }
    return if (move?.contains('\'') == true) -base else base
}

@Composable
private fun CirclesView(
    cube: RubikCube,
    move: String?,
    progress: Float
) {
    val permFaces = listOf(Face.U, Face.R, Face.F, Face.D, Face.L, Face.B)

    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        val w = size.width
        val h = size.height
        // Koordinatlar birim uzayda: daire merkezleri eskenar ucgende,
        // yaricap 0.30, halka araligi 0.016.
        val scale = minOf(w / 1.02f, h / 1.06f)
        val cx = w / 2f
        val cy = h / 2f + scale * 0.055f
        fun pt(x: Float, y: Float) = Offset(cx + x * scale, cy + y * scale)

        val a = 0.22f
        val radius = 0.30f
        val ringGap = 0.016f
        val centers = listOf(
            pt(0f, -a),                    // ust
            pt(-a * 0.866f, a / 2f),       // sol alt
            pt(a * 0.866f, a / 2f)         // sag alt
        )
        val activeGroup = if (move == null) -1 else groupOf(move)

        // Iki dairenin kesisim noktalari (ekran koordinati)
        fun intersections(c1: Offset, r1: Float, c2: Offset, r2: Float): List<Offset> {
            val dx = c2.x - c1.x
            val dy = c2.y - c1.y
            val d = hypot(dx, dy)
            val aa = (r1 * r1 - r2 * r2 + d * d) / (2f * d)
            val hh = sqrt(maxOf(0f, r1 * r1 - aa * aa))
            val xm = c1.x + aa * dx / d
            val ym = c1.y + aa * dy / d
            return listOf(
                Offset(xm - hh * dy / d, ym + hh * dx / d),
                Offset(xm + hh * dy / d, ym - hh * dx / d)
            )
        }

        val rPx = radius * scale
        val gapPx = ringGap * scale

        // Kume merkezleri: daire kesisimlerinin dogru tarafi.
        // R sag ust dis, B sol ust dis, F merkez sag, L merkez sol,
        // D merkez ust, U alt (videodaki yerlesim).
        fun nominal(face: Int): Offset {
            val (c1, c2) = faceCircles[face]
            val pts = intersections(centers[c1], rPx, centers[c2], rPx)
            return when (face) {
                1 -> pts.maxByOrNull { it.x }!!          // R
                5 -> pts.maxByOrNull { kotlin.math.abs(it.x) }!! // B
                0 -> pts.maxByOrNull { it.y }!!          // U (alt)
                3 -> pts.minByOrNull { it.y }!!          // D (merkez ust)
                else -> pts.minByOrNull { kotlin.math.abs(it.x) }!! // F, L (ic)
            }
        }
        val nominals = Array(6) { nominal(it) }

        // Bir karenin noktasi: iki halkasinin kesisimi.
        // Nokta tanim geregi iki halkanin da ustundedir.
        fun slotPos(face: Int, index: Int): Offset {
            val (c1, c2) = faceCircles[face]
            val (i, j) = ringIndices(face, index)
            val pts = intersections(
                centers[c1], rPx - i * gapPx,
                centers[c2], rPx - j * gapPx
            )
            val n = nominals[face]
            return pts.minByOrNull { hypot(it.x - n.x, it.y - n.y) }!!
        }
        val slots = Array(54) { slotPos(it / 9, it % 9) }
        // Kume merkezleri (donen yuzun noktalari bunun etrafinda doner)
        val centroids = Array(6) { face ->
            var sx = 0f; var sy = 0f
            for (i in 0 until 9) { sx += slots[face * 9 + i].x; sy += slots[face * 9 + i].y }
            Offset(sx / 9f, sy / 9f)
        }

        // Daire gruplari: aktif grubun halkalari turuncu yanar.
        centers.forEachIndexed { group, center ->
            for (ring in 0..2) {
                val isActive = group == activeGroup
                drawCircle(
                    color = if (isActive) Color(0xFFFF9800) else Color(0xFFB0BEC5),
                    radius = rPx - ring * gapPx,
                    center = center,
                    style = Stroke(width = if (isActive && ring == 0) 5f else 2f)
                )
            }
        }

        val t = progress.coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        val perm = if (move != null) CubeSolver.movePermutation(move)
            else IntArray(54) { it }
        val moveFace = when (move?.firstOrNull()) {
            'U' -> 0; 'R' -> 1; 'F' -> 2; 'D' -> 3; 'L' -> 4; 'B' -> 5
            else -> -1
        }
        val dir = moveDirection(move)
        val twoPi = (2 * Math.PI).toFloat()

        for (dest in 0 until 54) {
            val src = perm[dest]
            val srcFace = src / 9
            val color = (cube.faces[permFaces[srcFace]]
                ?: Array(9) { CubeColor.GRAY })[src % 9]
            val from = slots[src]
            val to = slots[dest]
            val pos = when {
                src == dest || eased == 0f -> from
                srcFace == moveFace -> {
                    // Donen yuz: nokta kume merkezi etrafinda sabit
                    // yaricapla sadece aci degistirir.
                    val c = centroids[srcFace]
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
                    // Yana gecen nokta: aktif dairenin merkezi
                    // etrafinda, KENDI HALKASININ sabit yaricapiyla
                    // sadece aci degistirir. Halka cizgisini takip
                    // eder, disina savrulmaz. Varis noktasi da ayni
                    // halkada oldugu icin tam yerine oturur.
                    val pivot = centers[activeGroup]
                    val a1 = atan2(from.y - pivot.y, from.x - pivot.x)
                    val a2 = atan2(to.y - pivot.y, to.x - pivot.x)
                    var diff = a2 - a1
                    while (diff > Math.PI) diff -= twoPi
                    while (diff < -Math.PI) diff += twoPi
                    if (diff * dir < 0f) diff += dir * twoPi
                    val r = hypot(from.x - pivot.x, from.y - pivot.y)
                    val angle = a1 + diff * eased
                    Offset(pivot.x + r * cos(angle), pivot.y + r * sin(angle))
                }
            }
            val moving = src != dest && eased > 0f && eased < 1f
            val dotRadius = scale * 0.0085f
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
