package com.cubecenter.app.ui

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cubecenter.app.model.CubeColor
import com.cubecenter.app.model.CubeViewModel
import com.cubecenter.app.ui.theme.*

@Composable
fun CubeInputScreen(viewModel: CubeViewModel = viewModel<CubeViewModel>()) {
    val cubeState by viewModel.cubeState.collectAsState()
    val selectedFace by viewModel.selectedFace.collectAsState()
    val selectedColor by viewModel.selectedColor.collectAsState()
    val solution by viewModel.solution.collectAsState()
    val solutionStep by viewModel.solutionStep.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val isSolving by viewModel.isSolving.collectAsState()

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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(DarkSurface, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Cube3DView(
                faces = cubeState.faces,
                onSquareClick = { face, index ->
                    viewModel.setFace(face)
                    viewModel.setColor(face, index)
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Yüz: ${selectedFace.name}",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(8.dp))

        val faceColors = cubeState.faces[selectedFace] ?: Array(9) { CubeColor.WHITE }

        Column(
            modifier = Modifier.size(150.dp),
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
                                .clickable { viewModel.setColor(selectedFace, index) }
                        )
                    }
                }
            }
        }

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
                        .clickable { viewModel.setSelectedColor(cubeColor) }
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
            Button(onClick = { viewModel.changeFace(-1) }) {
                Text("< Önceki")
            }
            Button(onClick = { viewModel.changeFace(1) }) {
                Text("Sonraki >")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(onClick = { viewModel.solve() }, enabled = !isSolving) {
                Text(if (isSolving) "Çözülüyor..." else "Çöz")
            }
            Button(onClick = { viewModel.scrambleCube() }) {
                Text("Karıştır")
            }
            Button(onClick = { viewModel.resetCube() }) {
                Text("Sıfırla")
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
                    onClick = { viewModel.previousStep() },
                    enabled = solutionStep > 0
                ) {
                    Text("< Önceki Adım")
                }
                Button(
                    onClick = { viewModel.nextStep() },
                    enabled = solutionStep < solution.size
                ) {
                    Text("Sonraki Adım >")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
