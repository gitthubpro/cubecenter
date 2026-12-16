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
import com.cubecenter.app.model.CubeOrientation
import com.cubecenter.app.model.CubeViewModel
import com.cubecenter.app.model.Face
import com.cubecenter.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Cozum adimi animasyonunun hizi. Ceyrek tur suresi tanimlidir;
 * yarim tur (2) orantili olarak 1,5 kat uzun surer.
 */
private enum class AnimationSpeed(val label: String, val quarterTurnMillis: Int) {
    SLOW("Yavaş", 1200),
    NORMAL("Normal", 400),
    FAST("Hızlı", 200);

    fun durationFor(move: String): Int =
        if (move.contains("2")) quarterTurnMillis * 3 / 2 else quarterTurnMillis

    companion object {
        fun fromName(name: String?): AnimationSpeed =
            values().firstOrNull { it.name == name } ?: NORMAL
    }
}

@Composable
fun CubeInputScreen(viewModel: CubeViewModel = viewModel<CubeViewModel>()) {
    val cubeState by viewModel.cubeState.collectAsState()
    val selectedFace by viewModel.selectedFace.collectAsState()
    val selectedColor by viewModel.selectedColor.collectAsState()
    val topColor by viewModel.topColor.collectAsState()
    val frontColor by viewModel.frontColor.collectAsState()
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

    fun inverseMove(move: String): String = when {
        move.contains("2") -> move
        move.endsWith("'") -> move.dropLast(1)
        else -> move + "'"
    }

    val isLandscape =
        LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Cubecenter - Giriş",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Kup yonu secimi: merkezler boyanamaz, kullanici kupu
        // elinde nasil tuttugunu ust/on merkez rengiyle belirtir.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkSurface, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Text(
                text = "Küp Yönü (Merkezler)",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            OrientationColorRow(
                label = "Üst:",
                selected = topColor,
                enabled = !isAnimating && !isSolving,
                isOptionEnabled = { true },
                onSelect = { viewModel.setTopColor(it) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OrientationColorRow(
                label = "Ön:",
                selected = frontColor,
                enabled = !isAnimating && !isSolving,
                isOptionEnabled = { CubeOrientation.isValidFront(topColor, it) },
                onSelect = { viewModel.setFrontColor(it) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            val centers = CubeOrientation.centerColors(topColor, frontColor)
            Text(
                text = if (centers != null) {
                    "Üst ${topColor.displayName} · Ön ${frontColor.displayName} · " +
                        "Sağ ${centers.getValue(Face.R).displayName} · " +
                        "Arka ${centers.getValue(Face.B).displayName}"
                } else {
                    ""
                },
                color = Color.White,
                fontSize = 14.sp
            )
            Text(
                text = "Küpü elinizde tuttuğunuz gibi seçin; diğer merkezler " +
                    "otomatik yerleşir. Yön değişince küp sıfırlanır, " +
                    "sonra kareleri boyayın.",
                color = Color(0xFFB0BEC5),
                fontSize = 13.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscape) 200.dp else 320.dp)
                .background(DarkSurface, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Cube3DView(
                faces = cubeState.faces,
                onSquareClick = { face, index ->
                    if (!isAnimating) {
                        viewModel.setFace(face)
                        viewModel.setColor(face, index)
                    }
                },
                animatingMove = animatingMove,
                animationProgress = animationProgress.value
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        val centersNow = CubeOrientation.centerColors(topColor, frontColor)
        val entryOrder = listOf(Face.F, Face.R, Face.B, Face.L, Face.U, Face.D)
        val stepIndex = entryOrder.indexOf(selectedFace) + 1
        val centerName = centersNow?.get(selectedFace)?.displayName ?: ""
        val faceTitle = when (selectedFace) {
            Face.F -> "Ön yüz"
            Face.R -> "Sağ yüz"
            Face.B -> "Arka yüz"
            Face.L -> "Sol yüz"
            Face.U -> "Üst yüz"
            Face.D -> "Alt yüz"
        }
        val turnHint = when (selectedFace) {
            Face.F -> "Küpü ${topColor.displayName} merkez üstte, " +
                "${frontColor.displayName} merkez sana bakacak şekilde tut. " +
                "Önündeki yüzü gir."
            Face.R -> "Üst merkez yukarıda kalsın. Küpü üstten bakınca " +
                "saat yönünde çevir; sağdaki yüz önüne gelsin."
            Face.B -> "Aynı yönde bir kez daha çevir; arkadaki yüz önüne gelsin."
            Face.L -> "Aynı yönde bir kez daha çevir; soldaki yüz önüne gelsin."
            Face.U -> "Küpü başlangıçtaki gibi tut (${topColor.displayName} üstte, " +
                "${frontColor.displayName} önde), sonra üst yüzü kendine doğru yatırıp gir. " +
                "Karenin alt kenarı ${frontColor.displayName} merkeze komşu olmalı."
            Face.D -> "Küpü başlangıçtaki gibi tut, sonra alt yüzü kendinden " +
                "uzaklaştırarak yatırıp gir. Karenin üst kenarı " +
                "${frontColor.displayName} merkeze komşu olmalı."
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

        val faceColors = cubeState.faces[selectedFace] ?: Array(9) { CubeColor.WHITE }

        // Karenin dort kenarinin hangi merkezlere komsu oldugu:
        // kupu dogru yonde tuttugunu buradan kontrol et.
        val neighbors = when (selectedFace) {
            Face.U -> listOf(Face.B, Face.F, Face.L, Face.R)
            Face.D -> listOf(Face.F, Face.B, Face.L, Face.R)
            Face.F -> listOf(Face.U, Face.D, Face.L, Face.R)
            Face.B -> listOf(Face.U, Face.D, Face.R, Face.L)
            Face.R -> listOf(Face.U, Face.D, Face.F, Face.B)
            Face.L -> listOf(Face.U, Face.D, Face.B, Face.F)
        }
        fun neighborLabel(face: Face): String =
            centersNow?.get(face)?.displayName ?: ""
        Text(
            text = "↑ ${neighborLabel(neighbors[0])} merkezine komşu kenar",
            color = Color(0xFFB0BEC5), fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(4.dp))

        Column(
            modifier = Modifier.size(if (isLandscape) 120.dp else 150.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (row in 0 until 3) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 3) {
                        val index = row * 3 + col
                        val color = faceColors[index].toComposeColor()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(color, RoundedCornerShape(8.dp))
                                .border(
                                    width = if (index == 4) 3.dp else 1.dp,
                                    color = if (index == 4) Color.White else Color.Black,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable(enabled = !isAnimating) { viewModel.setColor(selectedFace, index) },
                            contentAlignment = Alignment.Center
                        ) {
                            // Beyaz merkezde kucuk renkli kup sembolu
                            if (index == 4 && faceColors[index] == CubeColor.WHITE) {
                                WhiteCenterSymbol(modifier = Modifier.fillMaxSize(0.62f))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "↓ ${neighborLabel(neighbors[1])} · " +
                "← ${neighborLabel(neighbors[2])} · " +
                "→ ${neighborLabel(neighbors[3])} merkezlerine komşu kenarlar",
            color = Color(0xFFB0BEC5), fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text("Bir Renk Seç", color = Color.White, fontSize = 16.sp)

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkSurface, RoundedCornerShape(16.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CubeColor.values().forEach { cubeColor ->
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cubeColor.toComposeColor())
                        .clickable(enabled = !isAnimating) { viewModel.setSelectedColor(cubeColor) }
                        .border(
                            width = if (selectedColor == cubeColor) 3.dp else 1.dp,
                            color = if (selectedColor == cubeColor) Color.White else Color.Black,
                            shape = CircleShape
                        )
                )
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

        // Animasyon hizi secimi. Animasyon sirasinda da degistirilebilir;
        // yeni hiz bir sonraki adimda gecerli olur.
        Text("Animasyon Hızı", color = Color.White, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            AnimationSpeed.values().forEach { speed ->
                val onSelect = {
                    animationSpeed = speed
                    preferences.edit()
                        .putString("animation_speed", speed.name)
                        .apply()
                }
                if (speed == animationSpeed) {
                    Button(onClick = onSelect) {
                        Text(speed.label)
                    }
                } else {
                    OutlinedButton(onClick = onSelect) {
                        Text(speed.label)
                    }
                }
            }
        }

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

/**
 * Yon secimi icin renk daireleri satiri.
 * Gecersiz secenekler (orn. onde ustun aynisi/karsiti) soluk gosterilir.
 */
@Composable
private fun OrientationColorRow(
    label: String,
    selected: CubeColor,
    enabled: Boolean,
    isOptionEnabled: (CubeColor) -> Boolean,
    onSelect: (CubeColor) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            modifier = Modifier.width(48.dp)
        )
        CubeColor.values().forEach { cubeColor ->
            val optionEnabled = enabled && isOptionEnabled(cubeColor)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .alpha(if (optionEnabled) 1f else 0.25f)
                    .clip(CircleShape)
                    .background(cubeColor.toComposeColor())
                    .clickable(enabled = optionEnabled) { onSelect(cubeColor) }
                    .border(
                        width = if (selected == cubeColor) 3.dp else 1.dp,
                        color = if (selected == cubeColor) Color.White else Color.Black,
                        shape = CircleShape
                    )
            )
        }
    }
}
