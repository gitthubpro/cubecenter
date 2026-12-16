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
    val solution by viewModel.solution.collectAsState()
    val solutionStep by viewModel.solutionStep.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val isSolving by viewModel.isSolving.collectAsState()

    // Cozum adimi animasyonu: hamle once 3B kupte donerek gosterilir,
    // animasyon bitince kup durumu guncellenir.
    var animatingMove by remember { mutableStateOf<String?>(null) }
    // Serbest gorunum: kup dondurulebilir/yakinlastirilabilir.
    var freeView by remember { mutableStateOf(false) }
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
            .then(
                if (isLandscape) Modifier.verticalScroll(rememberScrollState())
                else Modifier
            )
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
                    // Sadece secili yuz boyanir; yan yuze dokunma
                    // adimi degistirmez.
                    if (!isAnimating && face == selectedFace) {
                        viewModel.setColor(face, index)
                    }
                },
                animatingMove = animatingMove,
                animationProgress = animationProgress.value,
                focusFace = if (solution.isEmpty() && !freeView) selectedFace else null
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

        OutlinedButton(onClick = { freeView = !freeView }) {
            Text(if (freeView) "Renklere Dön" else "Küpü Döndür / Yakınlaştır")
        }
        Spacer(modifier = Modifier.height(8.dp))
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
