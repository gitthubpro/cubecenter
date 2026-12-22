package com.cubecenter.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubecenter.app.model.CubeColor
import com.cubecenter.app.model.CubeSolver
import com.cubecenter.app.model.Face
import com.cubecenter.app.model.RubikCube
import com.cubecenter.app.ui.theme.DarkBackground
import com.cubecenter.app.ui.theme.DarkSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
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
    var cubeStart by remember { mutableStateOf(startCube) }
    var moveList by remember { mutableStateOf(moves) }
    var step by remember { mutableStateOf(0) }
    var auto by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(true) }
    var speed by remember { mutableStateOf(0.5f) } // varsayilan yavas
    var singleStep by remember { mutableStateOf(0) }
    var info by remember { mutableStateOf<String?>(null) }
    // Acilista sorulur: Manuel mi Otomatik mi?
    var modeChosen by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    // Manuel mod durumu: kup kontrolu kullanicida
    var manualCube by remember { mutableStateOf(startCube) }
    var manualHistory by remember { mutableStateOf(listOf<String>()) }
    var manualMove by remember { mutableStateOf<String?>(null) }
    var manualBusy by remember { mutableStateOf(false) }
    // Son anlatilan manuel hamle (renkli gorsel icin)
    var explainMove by remember { mutableStateOf<String?>(null) }
    var explainCube by remember { mutableStateOf<RubikCube?>(null) }
    val manualProgress = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val shownCube = remember(step, cubeStart, moveList) {
        var cube = cubeStart
        for (i in 0 until step) cube = cube.makeMove(moveList[i])
        cube
    }
    val currentMove = moveList.getOrNull(step)
    val finished = step >= moveList.size

    LaunchedEffect(playing, step, speed, singleStep, moveList) {
        if (finished || (!playing && singleStep == 0)) return@LaunchedEffect
        val move = moveList[step]
        val base = if (move.contains("2")) 3200 else 2400
        progress.snapTo(0f)
        progress.animateTo(1f, tween((base / speed).toInt()))
        delay((800 / speed).toLong())
        step += 1
        progress.snapTo(0f)
        if (singleStep > 0) singleStep = 0
    }

    fun restart(play: Boolean) {
        scope.launch {
            playing = false
            progress.snapTo(0f)
            step = 0
            playing = play
        }
    }

    // Manuelden otomatiğe: küp kaldığı yerden çözülür
    fun switchToAuto() {
        if (manualBusy) return
        val from = manualCube
        val history = manualHistory
        auto = true
        modeChosen = true
        playing = false
        info = "Bir saniye kanka, çözümü buluyorum..."
        scope.launch {
            // Cozucu agir is: ana thread'de calisirsa uygulama
            // "durduruldu" (ANR) uyarisi verebilir, arka planda calis.
            val solved = withContext(Dispatchers.Default) {
                runCatching { CubeSolver.solve(from) }.getOrNull()
            } ?: history.reversed().map { inverseMove(it) }
            cubeStart = from
            moveList = solved
            step = 0
            playing = solved.isNotEmpty()
            info = if (solved.isEmpty())
                "Küp zaten çözülü kanka. 🎉"
            else "Kaldığın yerden çözüyorum. " +
                "${solved.size} adım var, hepsini tek tek anlatacağım."
        }
    }

    // Otomatikten manuele: küp o anki durumunda devralınır
    fun switchToManual() {
        playing = false
        manualCube = shownCube
        manualHistory = emptyList()
        auto = false
        modeChosen = true
        explainMove = null; explainCube = null
        info = "Küp sende kanka. Bir karenin üstünden sürükle, " +
            "o kat dönsün. Boş yerden sürükle, küpü çevirip bak."
    }

    fun isSolvedCube(c: RubikCube): Boolean =
        c.faces.values.all { stickers -> stickers.all { it == stickers[4] } }

    fun doManualMove(move: String, record: Boolean = true) {
        if (manualBusy) return
        val explanation = moveExplanation(move, manualCube)
        explainMove = move
        explainCube = manualCube
        scope.launch {
            manualBusy = true
            try {
                manualMove = move
                manualProgress.snapTo(0f)
                manualProgress.animateTo(1f, tween(700))
                manualCube = manualCube.makeMove(move)
                if (record) manualHistory = manualHistory + move
            } finally {
                // Kilit ne olursa olsun acilsin, manuel takili kalmasin
                manualMove = null
                manualProgress.snapTo(0f)
                manualBusy = false
            }
            info = if (isSolvedCube(manualCube))
                "🎉 Küp çözüldü! Bütün renkler evine döndü."
            else explanation
        }
    }

    if (!modeChosen) {
        AlertDialog(
            onDismissRequest = { modeChosen = true },
            title = { Text("3D/2D") },
            text = { Text("Nasıl çözmek istersin kanka?") },
            confirmButton = {
                Button(onClick = {
                    auto = false; playing = false; modeChosen = true
                    info = "Küp sende kanka. Bir karenin üstünden " +
                        "sürükle, o kat dönsün. Boş yerden sürükle, " +
                        "küpü çevirip bak."
                }) { Text("✋ Manuel") }
            },
            dismissButton = {
                Button(onClick = {
                    auto = true; modeChosen = true; playing = !finished
                }) { Text("▶ Otomatik") }
            }
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("Bu ekran ne anlatıyor?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HelpRow(
                        visual = {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                listOf(
                                    CubeColor.WHITE, CubeColor.YELLOW,
                                    CubeColor.RED, CubeColor.ORANGE,
                                    CubeColor.BLUE, CubeColor.GREEN
                                ).forEach { ColorDot(it, 11) }
                            }
                        },
                        text = "Her rengin bir evi var. " +
                            "Renkler evine dönünce küp biter."
                    )
                    HelpRow(
                        visual = {
                            Box(
                                modifier = Modifier
                                    .width(44.dp).height(5.dp)
                                    .background(
                                        Color(0xFFF5A524), RoundedCornerShape(3.dp)
                                    )
                            )
                        },
                        text = "Turuncu çizgi, renklerin gideceği yolu gösterir."
                    )
                    HelpRow(
                        visual = {
                            Text(
                                "↻", color = Color(0xFFF5A524),
                                fontSize = 30.sp, fontWeight = FontWeight.Bold
                            )
                        },
                        text = "Ok, katın hangi tarafa döneceğini gösterir. " +
                            "↺ olursa öbür tarafa döner."
                    )
                    HelpRow(
                        visual = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                listOf(
                                    listOf(CubeColor.RED, CubeColor.WHITE, CubeColor.BLUE),
                                    listOf(CubeColor.GREEN, CubeColor.YELLOW, CubeColor.ORANGE),
                                    listOf(CubeColor.BLUE, CubeColor.GREEN, CubeColor.WHITE)
                                ).forEach { rowColors ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        rowColors.forEach { ColorDot(it, 9) }
                                    }
                                }
                            }
                        },
                        text = "Küçük noktalar küpün renkleridir. " +
                            "Çizgiyi izleyip yeni yerine giderler."
                    )
                    HelpRow(
                        visual = {
                            Text(
                                "🏠", fontSize = 24.sp
                            )
                        },
                        text = "Evindeki renk 54/54 olursa küp çözüldü demektir. " +
                            "Sayı bazen düşer, korkma; sonunda düzelir."
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showHelp = false }) { Text("Anladım") }
            }
        )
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
                "🎪 3D/2D",
                color = Color.White, fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Button(onClick = { showHelp = true }) { Text("?") }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            when {
                !auto && isSolvedCube(manualCube) && manualHistory.isNotEmpty() ->
                    "🎉 Küp çözüldü!"
                !auto ->
                    "Manuel mod · ${manualHistory.size} hamle" +
                        (manualHistory.lastOrNull()?.let { " · son: $it" } ?: "")
                finished && moveList.isNotEmpty() ->
                    "🎉 Küp çözüldü! Bütün renkler evine döndü."
                currentMove != null ->
                    "Hamle ${step + 1}/${moveList.size}: $currentMove"
                else -> "Karıştır'a bas, sonra Çöz'e bas."
            },
            color = Color.White, fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        // Anlatim: sabit yukseklik + sabit boyutlu renkli gorsel.
        // Metin 1 satir da olsa 3 satir da olsa yerlesim oynamaz.
        val displayMove: String?
        val displayCube: RubikCube?
        when {
            !auto && explainMove != null -> {
                displayMove = explainMove; displayCube = explainCube
            }
            auto && info == null && currentMove != null -> {
                displayMove = currentMove; displayCube = shownCube
            }
            else -> { displayMove = null; displayCube = null }
        }
        val visual = if (displayMove != null && displayCube != null)
            visualForMove(displayMove, displayCube)
        else neutralVisual(finished && moveList.isNotEmpty() || (!auto && isSolvedCube(manualCube) && manualHistory.isNotEmpty()))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .background(visual.tint, RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExplanationVisual(visual)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                info ?: when {
                    !auto ->
                        "Bir karenin üstünden sürükle, o kat dönsün. " +
                            "Boş yerden sürükle, küpü çevirip bak."
                    finished && moveList.isNotEmpty() ->
                        "Bitti ✓ Bütün renkler evine döndü. " +
                            "Küp çözüldü, aferin!"
                    currentMove != null ->
                        moveExplanation(currentMove, shownCube)
                    else -> "Karıştır'a bas, sonra Çöz'e bas. " +
                        "Her adımı sana anlatacağım."
                },
                color = Color.White, fontSize = 13.sp,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.9f)
                .background(Color(0xFF263238), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            CirclesView(
                cube = if (auto) shownCube else manualCube,
                move = if (auto) {
                    if (finished) null else currentMove
                } else manualMove,
                progress = if (auto) {
                    if (finished) 0f else progress.value
                } else manualProgress.value
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.3f)
                .background(DarkSurface, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Cube3DView(
                faces = (if (auto) shownCube else manualCube).faces,
                onSquareClick = { _, _ -> },
                animatingMove = if (auto) {
                    if (finished) null else currentMove
                } else manualMove,
                animationProgress = if (auto) progress.value
                else manualProgress.value,
                focusFace = null,
                onManualMove = if (auto) null
                else ({ move: String -> doManualMove(move) }),
                sizeFactor = 1.05f
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Kontroller: tek yatay sira, klavye arac cubugu gibi
        // yan yana; kaydirma yok, butun dugmeler ekrana sigar
        // (her dugme esit genislikte, kucuk yazi ve dar ic bosluk).
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Mod secimi: Manuel / Otomatik (durum korunarak gecilir)
            Button(
                onClick = { if (auto) switchToManual() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!auto) Color(0xFFFF8F00)
                    else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
            ) { Text("✋ Manuel", fontSize = 10.sp, maxLines = 1) }
            Button(
                onClick = { if (!auto) switchToAuto() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (auto) Color(0xFFFF8F00)
                    else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
            ) { Text("▶ Otomatik", fontSize = 10.sp, maxLines = 1) }

            if (auto) {
                Button(
                    onClick = { playing = !playing },
                    enabled = !finished,
                    modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) {
                    Text(
                        if (playing) "⏸ Duraklat" else "▶ Oynat",
                        fontSize = 10.sp, maxLines = 1
                    )
                }
                Button(
                    onClick = {
                        playing = false; info = null; singleStep += 1
                    },
                    enabled = !finished,
                    modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) { Text("⏭ Tek adım", fontSize = 10.sp, maxLines = 1) }
                Button(
                    onClick = { info = null; restart(false) },
                    modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) { Text("↺ Baştan", fontSize = 10.sp, maxLines = 1) }
                // Hiz: tek dugme, her basinca siradaki hiza gecer
                val speeds = listOf(
                    0.25f to "Ultra", 0.5f to "Yavaş",
                    1f to "Normal", 2f to "Hızlı"
                )
                Button(
                    onClick = {
                        val i = speeds.indexOfFirst { it.first == speed }
                        speed = speeds[(i + 1) % speeds.size].first
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF8F00)
                    ),
                    modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) {
                    Text(
                        "⏩ " + (speeds.firstOrNull {
                            it.first == speed
                        }?.second ?: "Yavaş"),
                        fontSize = 10.sp, maxLines = 1
                    )
                }
            } else {
                Button(
                    onClick = {
                        val last = manualHistory.lastOrNull()
                        if (last != null && !manualBusy) {
                            manualHistory = manualHistory.dropLast(1)
                            doManualMove(
                                inverseMove(last), record = false
                            )
                        }
                    },
                    enabled = manualHistory.isNotEmpty() && !manualBusy,
                    modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) { Text("↩ Geri Al", fontSize = 10.sp, maxLines = 1) }
                Button(
                    onClick = {
                        if (!manualBusy) {
                            manualCube = RubikCube()
                            manualHistory = emptyList()
                            explainMove = null; explainCube = null
                            info = "Sıfırladım, küp tertemiz oldu. " +
                                "Karıştır'a bas, kendin çözmeyi dene."
                        }
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
                ) { Text("↺ Sıfırla", fontSize = 10.sp, maxLines = 1) }
            }

            Button(
                onClick = {
                    val scramble = RubikCube.generateScramble()
                    var scrambled = RubikCube()
                    for (m in scramble) scrambled = scrambled.makeMove(m)
                    cubeStart = scrambled
                    manualCube = scrambled
                    manualHistory = emptyList()
                    moveList = scramble.reversed().map { inverseMove(it) }
                    scope.launch {
                        val solved = withContext(Dispatchers.Default) {
                            runCatching {
                                CubeSolver.solve(scrambled)
                            }.getOrNull()
                        }
                        if (solved != null && cubeStart == scrambled) {
                            moveList = solved
                        }
                    }
                    step = 0
                    playing = false
                    explainMove = null; explainCube = null
                    info = if (auto)
                        "Karıştırdım. Çöz'e bas, her adımı " +
                            "tek tek anlatayım."
                    else "Karıştırdım. Küp sende, parmağınla " +
                        "çevirerek çözmeyi dene."
                },
                modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
            ) { Text("🔀 Karıştır", fontSize = 10.sp, maxLines = 1) }
            Button(
                onClick = {
                    if (auto) {
                        info = null
                        restart(true)
                    } else switchToAuto()
                },
                modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 1.dp, vertical = 0.dp)
            ) { Text("✓ Çöz", fontSize = 10.sp, maxLines = 1) }
        }
    }

}

private fun inverseMove(move: String): String = when {
    move.contains("2") -> move
    move.contains('\'') -> move.dropLast(1)
    else -> "$move'"
}

// 7-8 yasa anlatir gibi: kisa cumle, gunluk kelime, teknik terim yok.
private fun moveExplanation(move: String, cube: RubikCube): String {
    val faceName = when (move.firstOrNull()) {
        'U' -> "Üst kat"; 'D' -> "Alt kat"
        'L' -> "Sol yan"; 'R' -> "Sağ yan"
        'F' -> "Ön yüz"; 'B' -> "Arka yüz"
        'M' -> "Ortadaki dilim (sol ile sağın arası)"
        'E' -> "Ortadaki dilim (üst ile altın arası)"
        else -> "Ortadaki dilim (ön ile arkanın arası)"
    }
    val direction = when {
        move.contains("2") -> "yarım tur dönüyor, iki kez çevirmiş gibi"
        move.contains('\'') -> "ok yönünde, saatin tersine ↺ dönüyor"
        else -> "ok yönünde, saat gibi ↻ dönüyor"
    }
    fun atHome(c: RubikCube): Int {
        var ok = 0
        for ((_, stickers) in c.faces) {
            val center = stickers[4]
            ok += stickers.count { it == center }
        }
        return ok
    }
    val before = atHome(cube)
    val after = atHome(cube.makeMove(move))
    val extra = when {
        after > before -> " Bak, evine dönen renk çoğaldı!"
        after < before -> " Sayı biraz düşebilir, korkma; sonunda düzelir."
        else -> ""
    }
    return "$faceName $direction. Turuncu çizgi yolu gösteriyor, " +
        "renkler onu izleyip yeni yerine gidiyor. " +
        "Evindeki renk: $before/54 → $after/54.$extra"
}

// Renkli gorsel anlatim verisi: donen yuzun gercek merkez rengi,
// donus oku ve o adimda yer degistiren gercek renkler.
private data class ExplainVisual(
    val mainColors: List<CubeColor>,
    val arrow: String,
    val movingColors: List<CubeColor>,
    val tint: Color
)

private fun visualForMove(move: String, cube: RubikCube): ExplainVisual {
    fun center(face: Face): CubeColor =
        (cube.faces[face] ?: Array(9) { CubeColor.GRAY })[4]
    val mainColors = when (move.firstOrNull()) {
        'U' -> listOf(center(Face.U)); 'D' -> listOf(center(Face.D))
        'L' -> listOf(center(Face.L)); 'R' -> listOf(center(Face.R))
        'F' -> listOf(center(Face.F)); 'B' -> listOf(center(Face.B))
        'M' -> listOf(center(Face.L), center(Face.R))
        'E' -> listOf(center(Face.U), center(Face.D))
        else -> listOf(center(Face.F), center(Face.B))
    }
    val arrow = when {
        move.contains("2") -> "↻↻"
        move.contains('\'') -> "↺"
        else -> "↻"
    }
    val after = cube.makeMove(move)
    val moving = mutableSetOf<CubeColor>()
    for (face in Face.values()) {
        val b = cube.faces[face] ?: continue
        val a = after.faces[face] ?: continue
        for (i in 0 until 9) if (b[i] != a[i]) moving.add(b[i])
    }
    return ExplainVisual(
        mainColors = mainColors,
        arrow = arrow,
        movingColors = moving.sortedBy { it.ordinal }.take(6),
        tint = mainColors.first().toComposeColor().copy(alpha = 0.20f)
    )
}

private fun neutralVisual(solved: Boolean): ExplainVisual = ExplainVisual(
    mainColors = listOf(
        CubeColor.WHITE, CubeColor.YELLOW, CubeColor.RED,
        CubeColor.ORANGE, CubeColor.BLUE, CubeColor.GREEN
    ),
    arrow = if (solved) "✓" else "•",
    movingColors = listOf(
        CubeColor.WHITE, CubeColor.YELLOW, CubeColor.RED,
        CubeColor.ORANGE, CubeColor.BLUE, CubeColor.GREEN
    ),
    tint = Color(0xFF263238)
)

@Composable
private fun ColorDot(color: CubeColor, sizeDp: Int) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .background(color.toComposeColor(), CircleShape)
            .border(1.dp, Color.Black.copy(alpha = 0.45f), CircleShape)
    )
}

// Sabit boyutlu renkli gorsel: buyuk renk karesi + ok + renk noktalari.
// Boyut hic degismez, metin degisince yerlesim oynamaz.
@Composable
private fun ExplanationVisual(visual: ExplainVisual) {
    Column(
        modifier = Modifier.width(84.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.height(34.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (visual.mainColors.size == 1) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(
                            visual.mainColors[0].toComposeColor(),
                            RoundedCornerShape(6.dp)
                        )
                        .border(
                            2.dp, Color.White.copy(alpha = 0.85f),
                            RoundedCornerShape(6.dp)
                        )
                )
            } else if (visual.mainColors.size == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    visual.mainColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 30.dp)
                                .background(c.toComposeColor(), RoundedCornerShape(4.dp))
                                .border(
                                    1.dp, Color.White.copy(alpha = 0.85f),
                                    RoundedCornerShape(4.dp)
                                )
                        )
                    }
                }
            } else {
                // Tarafsiz durum: alti rengin hepsi kucuk kareler
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    visual.mainColors.chunked(3).forEach { rowColors ->
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            rowColors.forEach { c ->
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .background(c.toComposeColor(), RoundedCornerShape(2.dp))
                                        .border(
                                            1.dp, Color.Black.copy(alpha = 0.4f),
                                            RoundedCornerShape(2.dp)
                                        )
                                )
                            }
                        }
                    }
                }
            }
            Text(
                visual.arrow,
                color = Color(0xFFF5A524),
                fontSize = if (visual.arrow.length > 1) 20.sp else 30.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        // Yer degistiren renkler: hep 6 sabit yuva, bos yuva gorunmez
        Row(
            modifier = Modifier.height(12.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until 6) {
                val c = visual.movingColors.getOrNull(i)
                if (c != null) ColorDot(c, 11)
                else Spacer(modifier = Modifier.size(11.dp))
            }
        }
    }
}

@Composable
private fun HelpRow(visual: @Composable () -> Unit, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.width(56.dp),
            contentAlignment = Alignment.Center
        ) { visual() }
        Spacer(modifier = Modifier.width(10.dp))
        Text(text, modifier = Modifier.weight(1f))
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
        'R' -> 0 to -1; 'L', 'M' -> 0 to 1
        'U' -> 1 to -1; 'D', 'E' -> 1 to 1
        'F', 'S' -> 2 to -1; else -> 2 to 1 // B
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
        // Aktif eksenin dairesi turuncu yanar: hamle varken hep
        // gorunur (dururken de), renklerin yolu belli olsun.
        if (move != null) {
            val c = axisCenters[axis]
            // Once yumusak parlama, ustune belirgin turuncu cizgi
            drawCircle(
                color = Color(0xFFFF8F00).copy(alpha = 0.25f),
                radius = RING_R * scale,
                center = pt(c[0], c[1]),
                style = Stroke(width = 7f * scale)
            )
            drawCircle(
                color = Color(0xFFFF8F00),
                radius = RING_R * scale,
                center = pt(c[0], c[1]),
                style = Stroke(width = 3f * scale)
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
