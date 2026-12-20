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
// ------------------------------------------------------------------
// Halkalar: kullanicinin gonderdigi HTML animasyonunun
// (Rubik's Cube Math) mantigi aynen tasindi; dogrulandi:
// her hamlede noktanin varis noktasi tam yerine oturuyor.
//
// Uc buyuk daire grubu var (ust, sol alt, sag alt), her biri
// R-5 / R / R+5 yaricapli 3 ince halkadan olusur. Alti yuzun
// 3x3 nokta kumeleri, dairelerin kesisim noktalarinda durur.
// Hamlede aktif eksenin dairesi turuncu yanar; yana gecen
// noktalar, kume merkezleri aktif dairenin halkasi boyunca
// yay cizerek ilerlerken kendi 3x3 ofsetlerini koruyup
// hedef kumenin ofsetine yumusakca donusur. Boylece noktalar
// halkanin cizgisini takip eder, dagilmaz. Donen yuzun
// noktalari kendi kumesi icinde doner.
//
// Koordinatlar HTML'deki 360x240 gorunum alaninda tanimli;
// cizimde ekrana olceklenir.
// Yuz sirasi HTML'deki gibi: 0=+x(R), 1=-x(L), 2=+y(U),
// 3=-y(D), 4=+z(F), 5=-z(B).
// ------------------------------------------------------------------

private const val RING_R = 67f
private const val GRID_SP = 5.4f

// Daire merkezleri: ust, sol alt, sag alt
private val circleCenters = arrayOf(
    floatArrayOf(180f, 87f),
    floatArrayOf(138f, 160f),
    floatArrayOf(222f, 160f)
)

// Yuz kumelerinin merkezleri (daire kesisimleri), HTML yuz sirasiyla
private val clusterCenters = arrayOf(
    floatArrayOf(204.2f, 149.5f), // R (+x) sag ic
    floatArrayOf(113.8f, 97.5f),  // L (-x) sol dis
    floatArrayOf(180f, 107.8f),   // U (+y) merkez ust
    floatArrayOf(180f, 212.2f),   // D (-y) alt
    floatArrayOf(155.8f, 149.5f), // F (+z) sol ic
    floatArrayOf(246.2f, 97.5f)   // B (-z) sag dis
)

// Eksen -> o eksenin hamlelerinde turuncu yanan dairenin merkezi
// (x ekseni sag alt, y ekseni ust, z ekseni sol alt)
private val axisCenters = arrayOf(
    circleCenters[2], circleCenters[0], circleCenters[1]
)

// Yuzun 3x3 izgara eksenleri (HTML'deki TT)
private val gridAxes = arrayOf(
    intArrayOf(2, 1), intArrayOf(2, 1), intArrayOf(0, 2),
    intArrayOf(0, 2), intArrayOf(0, 1), intArrayOf(0, 1)
)

private fun htmlFace(n: IntArray): Int = when {
    n[0] > 0 -> 0; n[0] < 0 -> 1
    n[1] > 0 -> 2; n[1] < 0 -> 3
    n[2] > 0 -> 4; else -> 5
}

// Etiketin (konum p, normal n) halkalardaki noktasi + yuz indisi
private fun ringPoint(p: FloatArray, n: IntArray): Triple<Float, Float, Int> {
    val f = htmlFace(n)
    val (a, b) = gridAxes[f]
    return Triple(
        clusterCenters[f][0] + p[a] * GRID_SP,
        clusterCenters[f][1] - p[b] * GRID_SP,
        f
    )
}

// Yuz sirasi U, R, F, D, L, B; karenin 3B konumu ve normali
// (CubeSolver'daki faceletCoord ile ayni tanim)
private fun faceletCoord(face: Int, index: Int): Pair<IntArray, IntArray> {
    val row = index / 3
    val col = index % 3
    return when (face) {
        0 -> intArrayOf(col - 1, 1, row - 1) to intArrayOf(0, 1, 0)
        1 -> intArrayOf(1, 1 - row, 1 - col) to intArrayOf(1, 0, 0)
        2 -> intArrayOf(col - 1, 1 - row, 1) to intArrayOf(0, 0, 1)
        3 -> intArrayOf(col - 1, -1, 1 - row) to intArrayOf(0, -1, 0)
        4 -> intArrayOf(-1, 1 - row, col - 1) to intArrayOf(-1, 0, 0)
        else -> intArrayOf(1 - col, 1 - row, -1) to intArrayOf(0, 0, -1)
    }
}

// Hamle parametreleri: eksen (0=x, 1=y, 2=z) ve donus yonu.
// Saat yonu hamle, yuzun dis normali etrafinda -90 derecedir.
private fun moveAxisDir(move: String?): Pair<Int, Int> {
    val base = when (move?.firstOrNull()) {
        'R' -> 0 to -1; 'L' -> 0 to 1
        'U' -> 1 to -1; 'D' -> 1 to 1
        'F' -> 2 to -1; else -> 2 to 1 // B
    }
    return if (move?.contains('\'') == true) base.first to -base.second else base
}

private fun movePower(move: String?): Int =
    if (move?.contains("2") == true) 2 else 1

// Konumu eksen etrafinda aci kadar dondur (sag el kurali)
private fun rotateAround(p: IntArray, axis: Int, angle: Float): FloatArray {
    val c = cos(angle)
    val s = sin(angle)
    val x = p[0].toFloat(); val y = p[1].toFloat(); val z = p[2].toFloat()
    return when (axis) {
        0 -> floatArrayOf(x, y * c - z * s, y * s + z * c)
        1 -> floatArrayOf(x * c + z * s, y, -x * s + z * c)
        else -> floatArrayOf(x * c - y * s, x * s + y * c, z)
    }
}

@Composable
private fun CirclesView(
    cube: RubikCube,
    move: String?,
    progress: Float
) {
    val permFaces = listOf(Face.U, Face.R, Face.F, Face.D, Face.L, Face.B)

    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        // 360x240 gorunum alanini ekrana sigdir
        val scale = minOf(size.width / 360f, size.height / 240f)
        val ox = (size.width - 360f * scale) / 2f
        val oy = (size.height - 240f * scale) / 2f
        fun pt(x: Float, y: Float) = Offset(ox + x * scale, oy + y * scale)

        val t = progress.coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        val (axis, dir) = moveAxisDir(move)
        val power = movePower(move)

        // Daire gruplari: her biri 3 ince halka
        for (center in circleCenters) {
            for (r in floatArrayOf(RING_R + 5f, RING_R, RING_R - 5f)) {
                drawCircle(
                    color = Color(0xFF9FB3B3).copy(alpha = 0.35f),
                    radius = r * scale,
                    center = pt(center[0], center[1]),
                    style = Stroke(width = 0.7f * scale)
                )
            }
        }
        // Aktif eksenin dairesi turuncu yanar (hamle ortasinda en parlak)
        if (move != null && t > 0f) {
            val c = axisCenters[axis]
            drawCircle(
                color = Color(0xFFF5A524).copy(alpha = sin(Math.PI.toFloat() * t)),
                radius = RING_R * scale,
                center = pt(c[0], c[1]),
                style = Stroke(width = 1.6f * scale)
            )
        }

        val perm = if (move != null) CubeSolver.movePermutation(move)
            else IntArray(54) { it }
        val twoPi = (2 * Math.PI).toFloat()

        for (dest in 0 until 54) {
            val src = perm[dest]
            val (p, n) = faceletCoord(src / 9, src % 9)
            val color = (cube.faces[permFaces[src / 9]]
                ?: Array(9) { CubeColor.GRAY })[src % 9]
            val pf = floatArrayOf(p[0].toFloat(), p[1].toFloat(), p[2].toFloat())
            val pos = when {
                src == dest || eased == 0f -> {
                    val (x, y, _) = ringPoint(pf, n)
                    pt(x, y)
                }
                n[axis] != 0 -> {
                    // Donen yuz: nokta kendi kumesi icinde doner
                    val angle = eased * dir * power * (Math.PI / 2).toFloat()
                    val (x, y, _) = ringPoint(rotateAround(p, axis, angle), n)
                    pt(x, y)
                }
                else -> {
                    // Yana gecen nokta: kume merkezi aktif dairenin
                    // halkasi boyunca yay cizer, 3x3 ofset hedef
                    // kumenin ofsetine donusur (HTML'deki draw)
                    val (dp, dn) = faceletCoord(dest / 9, dest % 9)
                    val dpf = floatArrayOf(
                        dp[0].toFloat(), dp[1].toFloat(), dp[2].toFloat()
                    )
                    val (ax, ay, af) = ringPoint(pf, n)
                    val (bx, by, bf) = ringPoint(dpf, dn)
                    val c = axisCenters[axis]
                    val ca = clusterCenters[af]
                    val cb = clusterCenters[bf]
                    val a0 = atan2(ca[1] - c[1], ca[0] - c[0])
                    val a1 = atan2(cb[1] - c[1], cb[0] - c[0])
                    var diff = a1 - a0
                    while (diff > Math.PI) diff -= twoPi
                    while (diff < -Math.PI) diff += twoPi
                    val angle = a0 + diff * eased
                    val x = c[0] + RING_R * cos(angle) +
                        (ax - ca[0]) * (1f - eased) + (bx - cb[0]) * eased
                    val y = c[1] + RING_R * sin(angle) +
                        (ay - ca[1]) * (1f - eased) + (by - cb[1]) * eased
                    pt(x, y)
                }
            }
            drawCircle(
                color = color.toComposeColor(),
                radius = 1.9f * scale,
                center = pos
            )
        }
    }
}
