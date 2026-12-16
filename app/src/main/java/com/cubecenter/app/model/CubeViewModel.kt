package com.cubecenter.app.model

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread

class CubeViewModel : ViewModel() {
    private val _cubeState = MutableStateFlow(RubikCube())
    val cubeState: StateFlow<RubikCube> = _cubeState.asStateFlow()

    private val _selectedFace = MutableStateFlow(Face.F)
    val selectedFace: StateFlow<Face> = _selectedFace.asStateFlow()

    private val _selectedColor = MutableStateFlow(CubeColor.WHITE)
    val selectedColor: StateFlow<CubeColor> = _selectedColor.asStateFlow()

    /** Kup yonu: ust merkez rengi. Diger merkezler buna gore yerlesir. */
    private val _topColor = MutableStateFlow(CubeColor.WHITE)
    val topColor: StateFlow<CubeColor> = _topColor.asStateFlow()

    /** Kup yonu: on merkez rengi (ustun aynisi/karsiti olamaz). */
    private val _frontColor = MutableStateFlow(CubeColor.GREEN)
    val frontColor: StateFlow<CubeColor> = _frontColor.asStateFlow()

    private val _solution = MutableStateFlow<List<String>>(emptyList())
    val solution: StateFlow<List<String>> = _solution.asStateFlow()

    /** Cozumun kac hamlesinin uygulandigi (0 = hicbiri). */
    private val _solutionStep = MutableStateFlow(0)
    val solutionStep: StateFlow<Int> = _solutionStep.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isSolving = MutableStateFlow(false)
    val isSolving: StateFlow<Boolean> = _isSolving.asStateFlow()

    /** Cozumun basladigi kup durumu; adimlar buradan yeniden hesaplanir. */
    private var solutionStart: RubikCube? = null

    fun setColor(face: Face, index: Int) {
        val currentCube = _cubeState.value
        val currentColors = currentCube.faces[face]?.copyOf() ?: return

        currentColors[index] = _selectedColor.value

        val newFaces = currentCube.faces.toMutableMap()
        newFaces[face] = currentColors

        _cubeState.value = RubikCube(newFaces)
        clearSolution()
    }

    fun setFace(face: Face) {
        _selectedFace.value = face
    }

    fun setSelectedColor(color: CubeColor) {
        _selectedColor.value = color
    }

    /**
     * Ust merkez rengini degistirir. On renk yeni ustle cakisiyorsa
     * (ayni veya karsit) gecerli ilk renge cekilir.
     * Yon degisimi kupu secilen yonde cozulmus hale sifirlar;
     * boyanmis kareler korunmaz.
     */
    fun setTopColor(color: CubeColor) {
        if (color == _topColor.value) return
        _topColor.value = color
        if (!CubeOrientation.isValidFront(color, _frontColor.value)) {
            _frontColor.value = CubeColor.values()
                .first { CubeOrientation.isValidFront(color, it) }
        }
        applyOrientation()
    }

    /**
     * On merkez rengini degistirir. Gecersiz secim (ustun aynisi
     * veya karsiti) yok sayilir. Yon degisimi kupu sifirlar.
     */
    fun setFrontColor(color: CubeColor) {
        if (color == _frontColor.value) return
        if (!CubeOrientation.isValidFront(_topColor.value, color)) return
        _frontColor.value = color
        applyOrientation()
    }

    private fun applyOrientation() {
        _cubeState.value = RubikCube.solved(_topColor.value, _frontColor.value)
        clearSolution()
    }

    fun changeFace(direction: Int) {
        // Rehberli giris sirasi: on, sag, arka, sol, ust, alt.
        val faces = listOf(Face.F, Face.R, Face.B, Face.L, Face.U, Face.D)
        val currentIndex = faces.indexOf(_selectedFace.value)
        val newIndex = (currentIndex + direction).coerceIn(0, faces.size - 1)
        _selectedFace.value = faces[newIndex]
    }

    fun solve() {
        if (_isSolving.value) return
        val cube = _cubeState.value
        val error = CubeSolver.validate(cube)
        if (error != null) {
            _errorMessage.value = error
            _solution.value = emptyList()
            _solutionStep.value = 0
            solutionStart = null
            return
        }
        if (cube.isSolved()) {
            _errorMessage.value = "Küp zaten çözülmüş durumda."
            _solution.value = emptyList()
            _solutionStep.value = 0
            solutionStart = null
            return
        }
        _errorMessage.value = null
        _isSolving.value = true
        thread {
            val result = CubeSolver.solve(cube)
            _isSolving.value = false
            if (result == null) {
                _errorMessage.value = "Çözüm bulunamadı. Renkleri kontrol edin."
            } else {
                solutionStart = cube
                _solution.value = result
                _solutionStep.value = 0
            }
        }
    }

    fun nextStep() {
        val moves = _solution.value
        if (_solutionStep.value < moves.size) {
            _solutionStep.value += 1
            applySteps()
        }
    }

    fun previousStep() {
        if (_solutionStep.value > 0) {
            _solutionStep.value -= 1
            applySteps()
        }
    }

    private fun applySteps() {
        val start = solutionStart ?: return
        var cube = start
        for (i in 0 until _solutionStep.value) {
            cube = cube.makeMove(_solution.value[i])
        }
        _cubeState.value = cube
    }

    fun resetCube() {
        // Girilen merkezler korunur; her yuz merkez rengiyle dolar.
        val centers = _cubeState.value.faces.mapValues { it.value[4] }
        _cubeState.value = RubikCube(
            centers.mapValues { (_, color) -> Array(9) { color } }
        )
        clearSolution()
    }

    fun scrambleCube() {
        val centers = _cubeState.value.faces.mapValues { it.value[4] }
        var cube = RubikCube(centers.mapValues { (_, color) -> Array(9) { color } })
        for (move in RubikCube.generateScramble()) {
            cube = cube.makeMove(move)
        }
        _cubeState.value = cube
        clearSolution()
    }

    private fun clearSolution() {
        _solution.value = emptyList()
        _solutionStep.value = 0
        _errorMessage.value = null
        solutionStart = null
    }
}
