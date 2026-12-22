package com.cubecenter.app.ui

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cubecenter.app.model.CubeColor
import com.cubecenter.app.model.CubeSolver
import com.cubecenter.app.model.CubeViewModel
import com.cubecenter.app.model.RubikCube
import com.cubecenter.app.model.Face
import com.cubecenter.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Cozum adimi animasyonunun hizi. Ceyrek tur suresi tanimlidir;
 * yarim tur (2) orantili olarak 1,5 kat uzun surer.
 */
private enum class AnimationSpeed(val label: String, val quarterTurnMillis: Int) {
    SLOW("Yavaş", 3000),
    NORMAL("Normal", 900),
    FAST("Hızlı", 300);

    fun durationFor(move: String): Int =
        if (move.contains("2")) quarterTurnMillis * 3 / 2 else quarterTurnMillis

    companion object {
        fun fromName(name: String?): AnimationSpeed =
            values().firstOrNull { it.name == name } ?: NORMAL
    }
}


/**
 * Hamleyi, kupun o anki merkez renklerine gore aciklar.
 * Ornek: "R" -> kirmizi merkezli sag yuz saat yonunde.
 */
private fun moveExplanation(move: String, centers: Map<Face, CubeColor>): String {
    val face = when (move.firstOrNull()) {
        'U' -> Face.U; 'D' -> Face.D; 'L' -> Face.L
        'R' -> Face.R; 'F' -> Face.F; else -> Face.B
    }
    val faceName = when (face) {
        Face.U -> "üst"; Face.D -> "alt"; Face.L -> "sol"
        Face.R -> "sağ"; Face.F -> "ön"; Face.B -> "arka"
    }
    val center = centers[face]?.displayName ?: ""
    val direction = when {
        move.contains("2") -> "yarım tur (180°) çevir"
        move.endsWith("'") -> "saat yönünün tersine çeyrek tur çevir"
        else -> "saat yönünde çeyrek tur çevir"
    }
    val effect = when (face) {
        Face.U -> "Üst katman döner; üstteki köşe ve kenarlar yer değiştirir, alt katmanlar bozulmaz."
        Face.D -> "Alt katman döner; alttaki parçalar üst katmanlara dokunmadan yer değiştirir."
        Face.L -> "Sol katman döner; soldaki sütun üst, ön, alt ve arka arasında dolaşır."
        Face.R -> "Sağ katman döner; sağdaki sütun üst, arka, alt ve ön arasında dolaşır."
        Face.F -> "Ön katman döner; öndeki parçalar üst, sağ, alt ve sol kenarlara taşınır."
        Face.B -> "Arka katman döner; arkadaki parçalar üst, sol, alt ve sağ kenarlara taşınır."
    }
    return "$center merkezli $faceName yüzü ($move) $direction. $effect"
}

@Composable
fun CubeInputScreen(viewModel: CubeViewModel = viewModel<CubeViewModel>()) {
    val cubeState by viewModel.cubeState.collectAsState()
    val selectedFace by viewModel.selectedFace.collectAsState()
    val selectedColor by viewModel.selectedColor.collectAsState()
    val solution by viewModel.solution.collectAsState()
    val solutionStep by viewModel.solutionStep.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val isSolving by viewModel.isSolving.collectAsState()

    // Cozum adimi animasyonu: hamle once 3B kupte donerek gosterilir,
    // animasyon bitince kup durumu guncellenir.
    var animatingMove by remember { mutableStateOf<String?>(null) }
    val animationProgress = remember { Animatable(0f) }

    // Animasyon hizi secimi kalicidir (SharedPreferences).
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("cubecenter_settings", Context.MODE_PRIVATE)
    }
    var animationSpeed by remember {
        mutableStateOf(
            AnimationSpeed.fromName(preferences.getString("animation_speed", null))
        )
    }
    val coroutineScope = rememberCoroutineScope()
    var autoPlay by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    // Cozum Soleni ekrani verisi (baslangic kupu + hamleler)
    var showData by remember { mutableStateOf<Pair<RubikCube, List<String>>?>(null) }
    var showLoading by remember { mutableStateOf(false) }
    val isAnimating = animatingMove != null

    fun animateStep(move: String, after: () -> Unit) {
        if (animatingMove != null) return // Cift tiklama animasyonu bozamaz
        // Sure, adim baslarken secili hizdan alinir; animasyon sirasinda
        // hiz degisirse suren animasyon etkilenmez, yeni hiz sonraki
        // adimda gecerli olur.
        val durationMillis = animationSpeed.durationFor(move)
        coroutineScope.launch {
            animatingMove = move
            animationProgress.snapTo(0f)
            animationProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMillis)
            )
            after()
            animatingMove = null
            animationProgress.snapTo(0f)
        }
    }

    LaunchedEffect(autoPlay, solutionStep, animatingMove) {
        if (autoPlay && animatingMove == null &&
            solution.isNotEmpty() && solutionStep < solution.size
        ) {
            kotlinx.coroutines.delay(600)
            if (autoPlay && animatingMove == null &&
                solutionStep < solution.size
            ) {
                animateStep(solution[solutionStep]) { viewModel.nextStep() }
            }
        }
        if (solutionStep >= solution.size) autoPlay = false
    }

    fun inverseMove(move: String): String = when {
        move.contains("2") -> move
        move.endsWith("'") -> move.dropLast(1)
        else -> move + "'"
    }

    val isLandscape =
        LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE

    if (showData != null) {
        SolutionShowScreen(
            startCube = showData!!.first,
            moves = showData!!.second,
            onBack = { showData = null }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .then(
                if (isLandscape) Modifier.verticalScroll(rememberScrollState())
                else Modifier
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(48.dp))
            Text(
                text = "Cubecenter - Giriş",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = { showHelp = true }) {
                Text("?", color = Color.White, fontSize = 22.sp,
                    fontWeight = FontWeight.Bold)
            }
        }
        if (showHelp) {
            AlertDialog(
                onDismissRequest = { showHelp = false },
                title = { Text("Nasıl Çalışır?") },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        HelpRow(
                            "Ortadaki renkler hiç yer değiştirmez. " +
                                "Beyazın karşısında sarı, kırmızının " +
                                "karşısında turuncu, yeşilin karşısında " +
                                "mavi var. Her renk, ortadaki kendi " +
                                "renginin yanına gitmek ister."
                        ) {
                            Column(
                                verticalArrangement =
                                    Arrangement.spacedBy(4.dp)
                            ) {
                                HelpPair(CubeColor.WHITE, CubeColor.YELLOW)
                                HelpPair(CubeColor.RED, CubeColor.ORANGE)
                                HelpPair(CubeColor.GREEN, CubeColor.BLUE)
                            }
                        }
                        HelpRow(
                            "Küpü elinde nasıl tutuyorsan renkleri " +
                                "öyle boya. Ortadaki renkleri de " +
                                "boyayabilirsin."
                        ) {
                            HelpMiniCube()
                        }
                        HelpRow(
                            "Çözerken küpün önü hep sana baksın. " +
                                "Küpü elinde öbür tarafa çevirme."
                        ) {
                            Text("🧭", fontSize = 34.sp)
                        }
                        HelpRow(
                            "Harfler tarafı söyler: U üst, D alt, " +
                                "L sol, R sağ, F ön, B arka."
                        ) {
                            HelpLetters()
                        }
                        HelpRow(
                            "Harf tek başına saat gibi çevir demek. " +
                                "Yanında ' varsa ters tarafa çevir. " +
                                "Yanında 2 varsa iki kez çevir."
                        ) {
                            Column(
                                horizontalAlignment =
                                    Alignment.CenterHorizontally
                            ) {
                                Text(
                                    "↻  ↺",
                                    color = Color(0xFFFF8F00),
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "↻↻",
                                    color = Color(0xFFFF8F00),
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        HelpRow(
                            "Renkler yavaş yavaş evine gider. " +
                                "Her adımda ne yapacağın üstte yazar. " +
                                "54/54 olunca küp çözüldü! 🎉"
                        ) {
                            Column(
                                horizontalAlignment =
                                    Alignment.CenterHorizontally,
                                verticalArrangement =
                                    Arrangement.spacedBy(4.dp)
                            ) {
                                Text("🏠", fontSize = 32.sp)
                                Row(
                                    horizontalArrangement =
                                        Arrangement.spacedBy(3.dp)
                                ) {
                                    HelpDot(CubeColor.WHITE, 9)
                                    HelpDot(CubeColor.YELLOW, 9)
                                    HelpDot(CubeColor.ORANGE, 9)
                                    HelpDot(CubeColor.RED, 9)
                                    HelpDot(CubeColor.GREEN, 9)
                                    HelpDot(CubeColor.BLUE, 9)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { showHelp = false }) { Text("Anladım") }
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isLandscape) Modifier.height(200.dp)
                    else Modifier.weight(1f)
                )
                .background(DarkSurface, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Cube3DView(
                faces = cubeState.faces,
                onSquareClick = { face, index ->
                    if (!isAnimating && face == selectedFace) {
                        viewModel.setColor(face, index)
                    }
                },
                animatingMove = animatingMove,
                animationProgress = animationProgress.value,
                focusFace = if (solution.isEmpty()) selectedFace else null
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        val centersNow = cubeState.faces.mapValues { it.value[4] }
        val entryOrder = listOf(Face.F, Face.R, Face.B, Face.L, Face.U, Face.D)
        val stepIndex = entryOrder.indexOf(selectedFace) + 1
        val centerName = centersNow[selectedFace]?.displayName ?: ""
        val faceTitle = when (selectedFace) {
            Face.F -> "Ön yüz"
            Face.R -> "Sağ yüz"
            Face.B -> "Arka yüz"
            Face.L -> "Sol yüz"
            Face.U -> "Üst yüz"
            Face.D -> "Alt yüz"
        }
        val turnHint = when (selectedFace) {
            Face.F -> "Küpü elinde rahat tut; sana bakan yüzü, merkeziyle birlikte yukarıdaki küpe dokunarak gir."
            Face.R -> "Üst yüz yukarıda kalsın. Küpü üstten bakınca saat yönünde çevir; sağdaki yüz önüne gelsin."
            Face.B -> "Aynı yönde bir kez daha çevir; arkadaki yüz önüne gelsin."
            Face.L -> "Aynı yönde bir kez daha çevir; soldaki yüz önüne gelsin."
            Face.U -> "Küpü ilk tuttuğun yöne geri getir, üst yüzü kendine doğru yatırıp gir. Alt kenar, ilk girdiğin ön merkeze komşu olmalı."
            Face.D -> "Küpü ilk tuttuğun yöne geri getir, alt yüzü kendinden uzaklaştırarak yatırıp gir. Üst kenar, ilk girdiğin ön merkeze komşu olmalı."
        }
        Text(
            text = "Adım $stepIndex/6 · $faceTitle (merkez: $centerName)",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = turnHint,
            color = Color(0xFFB0BEC5),
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Spacer(modifier = Modifier.height(10.dp))
        val faceColors = cubeState.faces[selectedFace] ?: Array(9) { CubeColor.WHITE }
        Column(
            modifier = Modifier.size(250.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (row in 0 until 3) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 3) {
                        val index = row * 3 + col
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(
                                    faceColors[index].toComposeColor(),
                                    RoundedCornerShape(8.dp)
                                )
                                .border(
                                    width = if (index == 4) 3.dp else 1.dp,
                                    color = if (index == 4) Color.White else Color.Black,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable(enabled = !isAnimating) {
                                    viewModel.setColor(selectedFace, index)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (index == 4 && selectedFace == Face.F) {
                                Text(
                                    "Cube",
                                    color = Color(0xFFC41E3A),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        Text("Bir Renk Seç", color = Color.White, fontSize = 16.sp)

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkSurface, RoundedCornerShape(16.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CubeColor.values().filter { it != CubeColor.GRAY }.forEach { cubeColor ->
                val count = cubeState.faces.values.sumOf { stickers ->
                    stickers.count { it == cubeColor }
                }
                val isFull = count >= 9
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .alpha(if (isFull) 0.3f else 1f)
                            .clip(CircleShape)
                            .background(cubeColor.toComposeColor())
                            .clickable(enabled = !isAnimating && !isFull) {
                                viewModel.setSelectedColor(cubeColor)
                            }
                            .border(
                                width = if (selectedColor == cubeColor) 3.dp else 1.dp,
                                color = if (selectedColor == cubeColor) Color.White else Color.Black,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "$count/9",
                        color = if (isFull) Color(0xFF81C784) else Color(0xFFB0BEC5),
                        fontSize = 12.sp,
                        fontWeight = if (isFull) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Button(onClick = { viewModel.changeFace(-1) }, enabled = !isAnimating) {
                Text("< Önceki")
            }
            Button(onClick = { viewModel.changeFace(1) }, enabled = !isAnimating) {
                Text("Sonraki >")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(onClick = { viewModel.solve() }, enabled = !isSolving && !isAnimating) {
                Text(if (isSolving) "Çözülüyor..." else "Çöz")
            }
            Button(onClick = { viewModel.scrambleCube() }, enabled = !isAnimating) {
                Text("Karıştır")
            }
            Button(onClick = { viewModel.resetCube() }, enabled = !isAnimating) {
                Text("Sıfırla")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                when {
                    solution.isNotEmpty() -> {
                        // Cozum baslangicini geri hesapla
                        var start = cubeState
                        for (i in solutionStep - 1 downTo 0) {
                            start = start.makeMove(inverseMove(solution[i]))
                        }
                        showData = start to solution
                    }
                    !cubeState.isSolved() &&
                        cubeState.faces.values.none { stickers ->
                            stickers.any { it == CubeColor.GRAY }
                        } && CubeSolver.validate(cubeState) == null -> {
                        // Girilmis kupun cozumunu oynat
                        showLoading = true
                        val entered = cubeState
                        coroutineScope.launch {
                            val result = kotlinx.coroutines.withContext(
                                kotlinx.coroutines.Dispatchers.Default
                            ) { CubeSolver.solve(entered) }
                            showLoading = false
                            if (result != null) showData = entered to result
                        }
                    }
                    else -> {
                        // Ornek karisik kup: cozum, karistirmanin tersi
                        val scramble = RubikCube.generateScramble()
                        var sample = RubikCube()
                        for (m in scramble) sample = sample.makeMove(m)
                        val solutionMoves = scramble.reversed().map { inverseMove(it) }
                        showData = sample to solutionMoves
                    }
                }
            },
            enabled = !isAnimating && !showLoading
        ) {
            Text(if (showLoading) "🎪 Hazırlanıyor..." else "🎪 3D/2D")
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Animasyon hizi secimi. Animasyon sirasinda da degistirilebilir;
        // yeni hiz bir sonraki adimda gecerli olur.
        Text("Animasyon Hızı", color = Color.White, fontSize = 16.sp)
        Slider(
            value = when (animationSpeed) {
                AnimationSpeed.SLOW -> 0f
                AnimationSpeed.NORMAL -> 0.5f
                AnimationSpeed.FAST -> 1f
            },
            onValueChange = { value ->
                val speed = when {
                    value < 0.25f -> AnimationSpeed.SLOW
                    value < 0.75f -> AnimationSpeed.NORMAL
                    else -> AnimationSpeed.FAST
                }
                animationSpeed = speed
                preferences.edit().putString("animation_speed", speed.name).apply()
            },
            valueRange = 0f..1f,
            steps = 1,
            modifier = Modifier.fillMaxWidth(0.85f)
        )
        Text(
            animationSpeed.label,
            color = Color(0xFFB0BEC5), fontSize = 13.sp
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = errorMessage!!,
                color = Color(0xFFFF8A80),
                fontSize = 15.sp
            )
        }

        if (solution.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Çözüm (${solution.size} hamle)",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = solution.mapIndexed { index, move ->
                    if (index == solutionStep) "[$move]" else move
                }.joinToString(" "),
                color = Color.White,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when {
                    animatingMove != null -> "Hamle uygulanıyor: $animatingMove"
                    solutionStep >= solution.size -> "Küp çözüldü!"
                    solutionStep == 0 -> "Başlamak için Sonraki Adım'a basın. İlk hamle: ${solution[0]}"
                    else -> "Adım $solutionStep/${solution.size} uygulandı. Sıradaki: ${solution[solutionStep]}"
                },
                color = Color.White,
                fontSize = 15.sp
            )
            if (solutionStep < solution.size) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = moveExplanation(
                        solution[solutionStep],
                        cubeState.faces.mapValues { it.value[4] }
                    ),
                    color = Color(0xFFB0BEC5),
                    fontSize = 14.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Button(onClick = { autoPlay = !autoPlay }) {
                    Text(if (autoPlay) "⏸ Duraklat" else "▶ Otomatik Oynat")
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    "$solutionStep / ${solution.size}",
                    color = Color.White, fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = {
                        // Onceki adim: son hamlenin tersi animasyonla gosterilir
                        animateStep(inverseMove(solution[solutionStep - 1])) {
                            viewModel.previousStep()
                        }
                    },
                    enabled = solutionStep > 0 && !isAnimating
                ) {
                    Text("< Önceki Adım")
                }
                Button(
                    onClick = {
                        animateStep(solution[solutionStep]) {
                            viewModel.nextStep()
                        }
                    },
                    enabled = solutionStep < solution.size && !isAnimating
                ) {
                    Text("Sonraki Adım >")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

// ------------------------------------------------------------------
// "Nasil Calisir?" penceresi: her satirda solda renkli gorsel,
// yaninda kisa ve sade yazi (7-8 yas dili). Gorsel alani sabit
// genisliktedir, yazilar hizali durur.
// ------------------------------------------------------------------

@Composable
private fun HelpRow(
    text: String,
    visual: @Composable () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.width(76.dp),
            contentAlignment = Alignment.Center
        ) {
            visual()
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HelpDot(color: CubeColor, sizeDp: Int = 16) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .background(color.toComposeColor(), CircleShape)
            .border(1.dp, Color.Black.copy(alpha = 0.45f), CircleShape)
    )
}

// Karsilikli iki renk: nokta <-> nokta
@Composable
private fun HelpPair(first: CubeColor, second: CubeColor) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        HelpDot(first)
        Text("↔", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        HelpDot(second)
    }
}

// Renkli 3x3 mini kup
@Composable
private fun HelpMiniCube() {
    val rows = listOf(
        listOf(CubeColor.RED, CubeColor.GREEN, CubeColor.BLUE),
        listOf(CubeColor.YELLOW, CubeColor.WHITE, CubeColor.ORANGE),
        listOf(CubeColor.GREEN, CubeColor.BLUE, CubeColor.RED)
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (row in rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (color in row) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .background(
                                color.toComposeColor(),
                                RoundedCornerShape(3.dp)
                            )
                            .border(
                                1.dp,
                                Color.Black.copy(alpha = 0.45f),
                                RoundedCornerShape(3.dp)
                            )
                    )
                }
            }
        }
    }
}

// Hamle harfleri renkli kucuk kutularda
@Composable
private fun HelpLetters() {
    val rows = listOf(
        listOf("U" to CubeColor.WHITE, "D" to CubeColor.YELLOW),
        listOf("L" to CubeColor.ORANGE, "R" to CubeColor.RED),
        listOf("F" to CubeColor.GREEN, "B" to CubeColor.BLUE)
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (row in rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((letter, color) in row) {
                    Box(
                        modifier = Modifier
                            .size(width = 30.dp, height = 26.dp)
                            .background(
                                color.toComposeColor(),
                                RoundedCornerShape(6.dp)
                            )
                            .border(
                                1.dp,
                                Color.Black.copy(alpha = 0.45f),
                                RoundedCornerShape(6.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            letter,
                            color = Color.Black,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
