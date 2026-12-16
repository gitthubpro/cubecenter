package com.cubecenter.app.model

import kotlin.random.Random

class RubikCube(
    val faces: Map<Face, Array<CubeColor>> = Face.values().associateWith { face ->
        Array(9) { getInitialColorForFace(face) }
    }
) {

    companion object {
        fun getInitialColorForFace(face: Face): CubeColor {
            return when (face) {
                Face.U -> CubeColor.WHITE
                Face.D -> CubeColor.YELLOW
                Face.L -> CubeColor.ORANGE
                Face.R -> CubeColor.RED
                Face.F -> CubeColor.GREEN
                Face.B -> CubeColor.BLUE
            }
        }

        /**
         * Secilen yonde (ust/on merkez renkleri) cozulmus kup.
         * Merkezler secime gore yerlesir, her yuz merkezin rengiyle dolu olur.
         * Gecersiz secimde standart yone doner.
         */
        fun solved(top: CubeColor, front: CubeColor): RubikCube {
            val centers = CubeOrientation.centerColors(top, front)
                ?: return RubikCube()
            return RubikCube(
                Face.values().associateWith { face ->
                    Array(9) { centers.getValue(face) }
                }
            )
        }

        fun generateScramble(): List<String> {
            val moves = listOf("U", "D", "L", "R", "F", "B")
            val modifiers = listOf("", "'", "2")
            val scramble = mutableListOf<String>()
            var lastMove = ""
            for (i in 1..20) {
                var nextMove = moves[Random.nextInt(moves.size)]
                while (nextMove == lastMove) {
                    nextMove = moves[Random.nextInt(moves.size)]
                }
                val mod = modifiers[Random.nextInt(modifiers.size)]
                scramble.add(nextMove + mod)
                lastMove = nextMove
            }
            return scramble
        }
    }

    fun isSolved(): Boolean {
        for (face in Face.values()) {
            val stickers = faces[face] ?: return false
            val firstColor = stickers[0]
            if (stickers.any { it != firstColor }) {
                return false
            }
        }
        return true
    }

    fun copy(): RubikCube {
        val newMap = faces.mapValues { (_, arr) -> arr.copyOf() }
        return RubikCube(newMap)
    }

    /**
     * "R", "U'", "F2" gibi bir hamle uygular.
     * Permutasyon CubeSolver icindeki geometrik tanimdan gelir;
     * boylece cozucunun urettigi hamleler ekrandaki kupla bire bir uyusur.
     */
    fun makeMove(move: String): RubikCube {
        return CubeSolver.applyMove(this, move)
    }
}
