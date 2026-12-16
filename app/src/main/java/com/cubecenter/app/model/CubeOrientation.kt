package com.cubecenter.app.model

/**
 * Kup yonu (renk duzeni) secimi.
 *
 * Merkezler dogrudan boyanamaz; kullanici kupu elinde nasil tuttugunu
 * ust merkez ve on merkez rengini secerek belirtir. Diger merkezler
 * standart renk duzenine gore otomatik yerlesir:
 * karsit ciftler Beyaz-Sari, Kirmizi-Turuncu, Yesil-Mavi ve
 * yon (sag el kurali) mevcut duzenle ayni kalir.
 * Ornegin ust Beyaz, on Yesil ise sag Kirmizi olur.
 * Boylece 24 yonun tamami secilebilir; ornegin arka merkezde Beyaz
 * varsa on merkez Sari secilir.
 */
object CubeOrientation {

    fun opposite(color: CubeColor): CubeColor = when (color) {
        CubeColor.WHITE -> CubeColor.YELLOW
        CubeColor.YELLOW -> CubeColor.WHITE
        CubeColor.RED -> CubeColor.ORANGE
        CubeColor.ORANGE -> CubeColor.RED
        CubeColor.GREEN -> CubeColor.BLUE
        CubeColor.BLUE -> CubeColor.GREEN
        CubeColor.GRAY -> CubeColor.GRAY
    }

    /** On merkez, ust merkezle ayni veya onun karsiti olamaz. */
    fun isValidFront(top: CubeColor, front: CubeColor): Boolean =
        front != top && front != opposite(top)

    // Standart duzende her rengin ekseni:
    // Beyaz +Y (ust), Sari -Y, Kirmizi +X (sag), Turuncu -X,
    // Yesil +Z (on), Mavi -Z.
    private fun axisOf(color: CubeColor): IntArray = when (color) {
        CubeColor.WHITE -> intArrayOf(0, 1, 0)
        CubeColor.YELLOW -> intArrayOf(0, -1, 0)
        CubeColor.RED -> intArrayOf(1, 0, 0)
        CubeColor.ORANGE -> intArrayOf(-1, 0, 0)
        CubeColor.GREEN -> intArrayOf(0, 0, 1)
        CubeColor.BLUE -> intArrayOf(0, 0, -1)
        CubeColor.GRAY -> intArrayOf(0, 0, 0)
    }

    private fun colorOfAxis(axis: IntArray): CubeColor =
        CubeColor.values().first { axisOf(it).contentEquals(axis) }

    /**
     * Secilen ust/on merkez renklerine gore alti merkezin rengi.
     * Gecersiz secimde (on = ust veya karsiti) null doner.
     * Sag renk, duzenin yonunu koruyacak sekilde
     * sag = ust ekseni x on ekseni capraz carpimiyla bulunur.
     */
    fun centerColors(top: CubeColor, front: CubeColor): Map<Face, CubeColor>? {
        if (!isValidFront(top, front)) return null
        val up = axisOf(top)
        val fwd = axisOf(front)
        val rightAxis = intArrayOf(
            up[1] * fwd[2] - up[2] * fwd[1],
            up[2] * fwd[0] - up[0] * fwd[2],
            up[0] * fwd[1] - up[1] * fwd[0]
        )
        val right = colorOfAxis(rightAxis)
        return mapOf(
            Face.U to top,
            Face.D to opposite(top),
            Face.F to front,
            Face.B to opposite(front),
            Face.R to right,
            Face.L to opposite(right)
        )
    }

    /**
     * Kup merkezlerinin gecerli bir yon (standart duzenin dondurulmus
     * hali) olup olmadigini kontrol eder.
     */
    fun hasValidCenters(cube: RubikCube): Boolean {
        val centers = Face.values().associateWith { face ->
            cube.faces[face]?.get(4) ?: return false
        }
        val expected = centerColors(
            centers.getValue(Face.U),
            centers.getValue(Face.F)
        ) ?: return false
        return expected == centers
    }

    /**
     * Kupu, renkleri yeniden esleyerek standart yone (ust Beyaz,
     * on Yesil, sag Kirmizi) cevirir. Merkezler gecerli bir yon
     * olusturmuyorsa null doner.
     *
     * Hamleler yuzlere gore tanimli oldugu icin normalize edilmis
     * kup icin bulunan cozum, kup ayni yonde tutuldugu surece
     * gercek kupte de aynen gecerlidir.
     */
    fun normalize(cube: RubikCube): RubikCube? {
        if (!hasValidCenters(cube)) return null
        // Her merkez rengi, standart duzende o yuzun rengine eslenir.
        val remap = Face.values().associate { face ->
            cube.faces.getValue(face)[4] to RubikCube.getInitialColorForFace(face)
        }
        val faces = cube.faces.mapValues { (_, stickers) ->
            Array(9) { i -> remap.getValue(stickers[i]) }
        }
        return RubikCube(faces)
    }
}
