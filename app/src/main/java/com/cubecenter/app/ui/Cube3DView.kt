package com.cubecenter.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import com.cubecenter.app.model.CubeColor
import com.cubecenter.app.model.Face
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class FaceSquare(
    val face: Face,
    val index: Int,
    val corners: List<Offset>,
    val color: Color,
    val z: Float,
    val isWhiteCenter: Boolean = false
)

/**
 * Beyaz merkez sembolu: gercek kupteki merkez logosuna benzer sekilde
 * beyaz merkez karesinin ortasina cizilen kucuk renkli kup simgesi.
 * Telifli logo kopyalanmaz; Canvas ile uc renkli yuzden olusan
 * izometrik mini kup cizilir. Noktalar karenin merkezine gore
 * normalize edilmistir (x saga, y yukari; kare kenari -1..1).
 */
private val whiteCenterSymbolFaces: List<Pair<List<Pair<Float, Float>>, Color>> = listOf(
    // Ust yuz (sari)
    listOf(0f to 0.52f, 0.45f to 0.26f, 0f to 0f, -0.45f to 0.26f) to Color(0xFFFFD500),
    // Sol yuz (kirmizi)
    listOf(-0.45f to 0.26f, 0f to 0f, 0f to -0.52f, -0.45f to -0.26f) to Color(0xFFC41E3A),
    // Sag yuz (mavi)
    listOf(0f to 0f, 0.45f to 0.26f, 0.45f to -0.26f, 0f to -0.52f) to Color(0xFF0051BA)
)

/** Sembol yuzlerini verilen nokta eslemesiyle cizer. */
private fun DrawScope.drawWhiteCenterSymbol(
    strokeWidth: Float,
    mapPoint: (Float, Float) -> Offset
) {
    for ((points, color) in whiteCenterSymbolFaces) {
        val path = Path().apply {
            val first = mapPoint(points[0].first, points[0].second)
            moveTo(first.x, first.y)
            for (i in 1 until points.size) {
                val p = mapPoint(points[i].first, points[i].second)
                lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(path, color)
        drawPath(path, Color.Black, style = Stroke(width = strokeWidth))
    }
}

/**
 * 2B izgara icin beyaz merkez sembolu. Sadece merkezi beyaz olan
 * yuzun merkez karesinde gosterilir.
 */
@Composable
fun WhiteCenterSymbol(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        drawWhiteCenterSymbol(strokeWidth = radius * 0.09f) { x, y ->
            Offset(center.x + x * radius, center.y - y * radius)
        }
    }
}

private data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z
    fun cross(other: Vec3): Vec3 = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x
    )
}

/**
 * Kare indeksi (satir * 3 + sutun) ile 3B konum eslemesi.
 * 2B izgara ve cozucu ile ayni tanim kullanilir:
 * her yuz disaridan bakildiginda satirlar yukaridan asagiya,
 * sutunlar soldan saga siralanir.
 */
private fun squareCenter(face: Face, index: Int): Vec3 {
    val row = index / 3
    val col = index % 3
    val a = (col - 1) * (2f / 3f)
    val b = (1 - row) * (2f / 3f)
    return when (face) {
        Face.U -> Vec3(a, 1f, -b)
        Face.D -> Vec3(a, -1f, b)
        Face.F -> Vec3(a, b, 1f)
        Face.B -> Vec3(-a, b, -1f)
        Face.L -> Vec3(-1f, b, a)
        Face.R -> Vec3(1f, b, -a)
    }
}

private fun faceNormal(face: Face): Vec3 = when (face) {
    Face.U -> Vec3(0f, 1f, 0f)
    Face.D -> Vec3(0f, -1f, 0f)
    Face.F -> Vec3(0f, 0f, 1f)
    Face.B -> Vec3(0f, 0f, -1f)
    Face.L -> Vec3(-1f, 0f, 0f)
    Face.R -> Vec3(1f, 0f, 0f)
}

private fun faceTangents(face: Face): Pair<Vec3, Vec3> = when (face) {
    Face.U, Face.D -> Vec3(1f, 0f, 0f) to Vec3(0f, 0f, 1f)
    Face.F, Face.B -> Vec3(1f, 0f, 0f) to Vec3(0f, 1f, 0f)
    Face.L, Face.R -> Vec3(0f, 0f, 1f) to Vec3(0f, 1f, 0f)
}

/** Rodrigues formuluyle vektorun birim eksen etrafinda dondurulmesi. */
private fun rotateAroundAxis(v: Vec3, axis: Vec3, angle: Float): Vec3 {
    val cosA = cos(angle)
    val sinA = sin(angle)
    return v * cosA + axis.cross(v) * sinA + axis * (axis.dot(v) * (1f - cosA))
}

/**
 * Hamle metnini (orn. "R", "U'", "F2", "M", "E'", "S2") donen
 * katmana cevirir: pozitif eksen, o eksen etrafinda toplam aci ve
 * katman koordinati (-1, 0 orta dilim, 1).
 * Yonler standarttir: M, L yonunde; E, D yonunde; S, F yonunde doner.
 * Animasyon bitince ekrandaki kup, CubeSolver'in urettigi yeni
 * durumla cakisir.
 */
private data class ParsedMove(val axis: Vec3, val angle: Float, val layer: Int)

private fun parseMove(move: String): ParsedMove? {
    if (move.isEmpty()) return null
    val quarter = (Math.PI / 2).toFloat()
    // harf -> (eksen, katman, ceyrek tur acisi pozitif eksen etrafinda)
    val (axis, layer, base) = when (move[0]) {
        'R' -> Triple(Vec3(1f, 0f, 0f), 1, -quarter)
        'L' -> Triple(Vec3(1f, 0f, 0f), -1, quarter)
        'M' -> Triple(Vec3(1f, 0f, 0f), 0, quarter)
        'U' -> Triple(Vec3(0f, 1f, 0f), 1, -quarter)
        'D' -> Triple(Vec3(0f, 1f, 0f), -1, quarter)
        'E' -> Triple(Vec3(0f, 1f, 0f), 0, quarter)
        'F' -> Triple(Vec3(0f, 0f, 1f), 1, -quarter)
        'B' -> Triple(Vec3(0f, 0f, 1f), -1, quarter)
        'S' -> Triple(Vec3(0f, 0f, 1f), 0, -quarter)
        else -> return null
    }
    val angle = when {
        move.contains("2") -> base * 2f
        move.contains("'") -> -base
        else -> base
    }
    return ParsedMove(axis, angle, layer)
}

@Composable
fun Cube3DView(
    faces: Map<Face, Array<CubeColor>>,
    onSquareClick: (Face, Int) -> Unit,
    modifier: Modifier = Modifier,
    animatingMove: String? = null,
    animationProgress: Float = 0f,
    focusFace: Face? = null,
    // Manuel mod: kareden surukleyince katman hamlesi uretilir,
    // bos alandan surukleyince gorunum doner.
    onManualMove: ((String) -> Unit)? = null,
    // Kup boyutu katsayisi: 3D/2D ekraninda alanini doldursun diye buyuk verilir
    sizeFactor: Float = 0.35f
) {
    // Trackball yonelimi (kuaterniyon): kup alt uste gelse bile
    // parmak hangi yone giderse kup o yone doner, ters donme olmaz.
    var orientation by remember {
        mutableStateOf(floatArrayOf(0.924f, 0.191f, -0.354f, 0.073f))
    }
    var scale by remember { mutableStateOf(1f) }

    fun quatFromEuler(rotationY: Float, rotationX: Float): FloatArray {
        // Once Y sonra X ekseninde dondurme (eski Euler sirasi)
        val cy = cos(rotationY / 2); val sy = sin(rotationY / 2)
        val cx = cos(rotationX / 2); val sx = sin(rotationX / 2)
        return floatArrayOf(
            cx * cy, sx * cy, cx * sy, -sx * sy
        )
    }

    fun quatMultiply(a: FloatArray, b: FloatArray): FloatArray =
        floatArrayOf(
            a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3],
            a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2],
            a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1],
            a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0]
        )

    LaunchedEffect(focusFace) {
        orientation = when (focusFace) {
            Face.F -> quatFromEuler(0f, 0f)
            Face.R -> quatFromEuler(-1.5708f, 0f)
            Face.B -> quatFromEuler(3.1416f, 0f)
            Face.L -> quatFromEuler(1.5708f, 0f)
            Face.U -> quatFromEuler(0f, 1.5708f)
            Face.D -> quatFromEuler(0f, -1.5708f)
            null -> quatFromEuler(-0.785f, 0.5f)
        }
        if (focusFace != null) scale = 1.6f
    }

    fun rotate(v: Vec3): Vec3 {
        val q = orientation
        // v' = v + 2 * cross(q.xyz, cross(q.xyz, v) + q.w * v)
        val tx = 2f * (q[2] * v.z - q[3] * v.y)
        val ty = 2f * (q[3] * v.x - q[1] * v.z)
        val tz = 2f * (q[1] * v.y - q[2] * v.x)
        return Vec3(
            v.x + q[0] * tx + (q[2] * tz - q[3] * ty),
            v.y + q[0] * ty + (q[3] * tx - q[1] * tz),
            v.z + q[0] * tz + (q[1] * ty - q[2] * tx)
        )
    }

    fun buildSquares(
        width: Float, height: Float,
        facesParam: Map<Face, Array<CubeColor>> = faces,
        animMove: String? = animatingMove,
        animProgress: Float = animationProgress
    ): List<FaceSquare> {
        val cubeSize = min(width, height) * sizeFactor * scale
        val cx = width / 2
        val cy = height / 2

        fun project(v: Vec3): Offset {
            val factor = 1f / (5f - v.z)
            return Offset(cx + v.x * factor * cubeSize, cy - v.y * factor * cubeSize)
        }

        // Animasyon varsa donen dilimin ekseni ve o anki acisi
        val parsed = animMove?.let { parseMove(it) }
        val moveAxis = parsed?.axis
        val moveAngle = (parsed?.angle ?: 0f) * animProgress.coerceIn(0f, 1f)

        val squares = mutableListOf<FaceSquare>()
        for (face in Face.values()) {
            val colors = facesParam[face] ?: continue
            val (t1, t2) = faceTangents(face)
            val half = 1f / 3f
            for (index in 0 until 9) {
                val center = squareCenter(face, index)
                var normal = faceNormal(face)
                var cornerVecs = listOf(
                    center + t1 * -half + t2 * -half,
                    center + t1 * half + t2 * -half,
                    center + t1 * half + t2 * half,
                    center + t1 * -half + t2 * half
                )
                // Kare donen dilimdeyse (merkezi eksen yonunde dis katmandaysa)
                // koseleri ve normali hamle acisiyla dondur
                val layerCoord = if (moveAxis != null) center.dot(moveAxis) else 0f
                val inMoveLayer = parsed != null && when (parsed.layer) {
                    1 -> layerCoord > 0.5f
                    -1 -> layerCoord < -0.5f
                    else -> kotlin.math.abs(layerCoord) < 0.5f
                }
                if (moveAxis != null && inMoveLayer) {
                    cornerVecs = cornerVecs.map { rotateAroundAxis(it, moveAxis, moveAngle) }
                    normal = rotateAroundAxis(normal, moveAxis, moveAngle)
                }
                // Kare izleyiciye donuk degilse cizme
                // (donmus normalin bakis yonundeki bileseni pozitifse onde)
                if (rotate(normal).z <= 0f) continue
                val rotatedCorners = cornerVecs.map { rotate(it) }
                squares.add(
                    FaceSquare(
                        face = face,
                        index = index,
                        corners = rotatedCorners.map { project(it) },
                        color = colors.getOrNull(index)?.toComposeColor() ?: Color.Gray,
                        z = rotatedCorners.map { it.z }.average().toFloat(),
                        // Sembol sadece merkezi beyaz olan yuzde gorunur;
                        // yon degisince beyaz merkez nereye giderse oraya gider.
                        isWhiteCenter = face == Face.F && index == 4
                    )
                )
            }
        }
        // Arkadan one dogru ciz
        return squares.sortedBy { it.z }
    }

    val manualMoveState = rememberUpdatedState(onManualMove)
    val facesState = rememberUpdatedState(faces)
    val animMoveState = rememberUpdatedState(animatingMove)
    val clickState = rememberUpdatedState(onSquareClick)

    fun rotateViewBy(pan: Offset, width: Int, height: Int) {
        val cubeWidth = min(width, height) * 0.7f * scale
        val radiansPerPixel = 3.1416f / cubeWidth.coerceAtLeast(1f)
        val delta = quatFromEuler(
            pan.x * radiansPerPixel,
            pan.y * radiansPerPixel
        )
        val rotated = quatMultiply(delta, orientation)
        val length = kotlin.math.sqrt(
            rotated.sumOf { (it * it).toDouble() }
        ).toFloat()
        orientation = FloatArray(4) { rotated[it] / length }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(onManualMove != null) {
                if (manualMoveState.value == null) {
                    // Otomatik/izleme: surukle = gorunum, cimdik = yakinlastir,
                    // dokun = kare secimi (ana akis)
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.5f, 4f)
                        rotateViewBy(pan, size.width, size.height)
                    }
                } else {
                    // Manuel hareket alani (HTML'deki pointerdown/move/up):
                    // parmak inince kare mi bos alan mi aninda belli olur;
                    // kareden surukleyince esik asilinca katman doner,
                    // bos alandan surukleyince gorunum parmagı takip eder.
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent().changes
                                .firstOrNull { it.pressed } ?: continue
                            down.consume()
                            val squares = buildSquares(
                                size.width.toFloat(), size.height.toFloat(),
                                facesState.value, animMoveState.value, 0f
                            )
                            val startSquare = squares.asReversed()
                                .firstOrNull {
                                    pointInQuad(down.position, it.corners)
                                }
                            var total = Offset.Zero
                            var fired = false
                            var lastPos = down.position
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes
                                    .firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val delta = change.position - lastPos
                                lastPos = change.position
                                change.consume()
                                if (startSquare == null) {
                                    rotateViewBy(delta, size.width, size.height)
                                } else if (!fired) {
                                    total += delta
                                    if (total.getDistance() > 14f) {
                                        // HTML turnFromDrag: surukleme
                                        // yonune en uygun katman hamlesi
                                        val p = squareCenter(
                                            startSquare.face, startSquare.index
                                        )
                                        // Her eksende karenin bulundugu
                                        // katman adaydir: dis katman yuz
                                        // hamlesi, orta katman dilim
                                        // hamlesi (M/E/S) uretir.
                                        fun layerOf(v: Float): Int = when {
                                            v > 0.5f -> 1
                                            v < -0.5f -> -1
                                            else -> 0
                                        }
                                        // harf -> ceyrek turda pozitif
                                        // eksen etrafinda donus isareti
                                        val candidates = listOf(
                                            Triple(
                                                Vec3(1f, 0f, 0f), layerOf(p.x),
                                                mapOf(1 to ("R" to -1f),
                                                    -1 to ("L" to 1f),
                                                    0 to ("M" to 1f))
                                            ),
                                            Triple(
                                                Vec3(0f, 1f, 0f), layerOf(p.y),
                                                mapOf(1 to ("U" to -1f),
                                                    -1 to ("D" to 1f),
                                                    0 to ("E" to 1f))
                                            ),
                                            Triple(
                                                Vec3(0f, 0f, 1f), layerOf(p.z),
                                                mapOf(1 to ("F" to -1f),
                                                    -1 to ("B" to 1f),
                                                    0 to ("S" to -1f))
                                            )
                                        )
                                        var best: String? = null
                                        var bestScore = -1f
                                        for ((axis, layer, byLayer) in candidates) {
                                            val (letter, sign) =
                                                byLayer.getValue(layer)
                                            for (prime in listOf(false, true)) {
                                                // Noktanin hizi: omega x p
                                                val omega = axis *
                                                    (sign * if (prime) -1f else 1f)
                                                val v = omega.cross(p)
                                                val rv = rotate(v)
                                                val screen = Offset(rv.x, -rv.y)
                                                val len = screen.getDistance()
                                                if (len < 0.01f) continue
                                                val score = (screen.x * total.x +
                                                    screen.y * total.y) /
                                                    (len * total.getDistance())
                                                if (score > bestScore) {
                                                    bestScore = score
                                                    best = letter +
                                                        if (prime) "'" else ""
                                                }
                                            }
                                        }
                                        if (best != null) {
                                            fired = true
                                            manualMoveState.value?.invoke(best)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            .then(
                if (onManualMove == null) Modifier.pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (animMoveState.value != null) return@detectTapGestures
                        val squares = buildSquares(
                            size.width.toFloat(), size.height.toFloat(),
                            facesState.value, null, 0f
                        )
                        for (sq in squares.asReversed()) {
                            if (pointInQuad(offset, sq.corners)) {
                                clickState.value(sq.face, sq.index)
                                break
                            }
                        }
                    }
                } else Modifier
            )
    ) {
        for (sq in buildSquares(size.width, size.height)) {
            val path = Path().apply {
                moveTo(sq.corners[0].x, sq.corners[0].y)
                for (i in 1 until sq.corners.size) {
                    lineTo(sq.corners[i].x, sq.corners[i].y)
                }
                close()
            }
            drawPath(path, sq.color)
            drawPath(path, Color.Black, style = Stroke(width = 4f))
            if (sq.isWhiteCenter) {
                // Beyaz merkezde renkli "Cube" yazisi
                val c = sq.corners
                val center = Offset(
                    c.map { it.x }.average().toFloat(),
                    c.map { it.y }.average().toFloat()
                )
                val edgeLength = (c[1] - c[0]).getDistance()
                val letters = listOf(
                    "C" to Color(0xFF00A651),
                    "u" to Color(0xFF0051BA),
                    "b" to Color(0xFFFF8A00),
                    "e" to Color(0xFFC41E3A)
                )
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        textSize = edgeLength * 0.34f
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        textAlign = android.graphics.Paint.Align.LEFT
                    }
                    val totalWidth = letters.sumOf {
                        paint.measureText(it.first).toDouble()
                    }.toFloat()
                    var x = center.x - totalWidth / 2f
                    val y = center.y + paint.textSize * 0.35f
                    for ((letter, color) in letters) {
                        paint.color = android.graphics.Color.rgb(
                            (color.red * 255).toInt(),
                            (color.green * 255).toInt(),
                            (color.blue * 255).toInt()
                        )
                        canvas.nativeCanvas.drawText(letter, x, y, paint)
                        x += paint.measureText(letter)
                    }
                }
            }
        }
    }
}

private fun pointInQuad(point: Offset, corners: List<Offset>): Boolean {
    var sign = 0
    for (i in corners.indices) {
        val a = corners[i]
        val b = corners[(i + 1) % corners.size]
        val cross = (b.x - a.x) * (point.y - a.y) - (b.y - a.y) * (point.x - a.x)
        val currentSign = when {
            cross > 0f -> 1
            cross < 0f -> -1
            else -> 0
        }
        if (currentSign != 0) {
            if (sign == 0) sign = currentSign
            else if (sign != currentSign) return false
        }
    }
    return true
}
