package com.cubecenter.app.model

/**
 * Kociemba iki fazli cozucu.
 *
 * Faz 1: kupu yonelimlerin sifir oldugu ve dilim kenarlarinin dilim
 * katmaninda bulundugu alt gruba getirir.
 * Faz 2: bu alt grup icinde kupu tamamen cozer.
 *
 * Tum tablolar geometrik tanimdan ilk kullanimda uretilir ve onbellekte tutulur.
 */
object CubeSolver {

    // Yuz sirasi: U, R, F, D, L, B. Renk indeksi de bu sirayla ayni:
    // 0 Beyaz (U), 1 Kirmizi (R), 2 Yesil (F), 3 Sari (D), 4 Turuncu (L), 5 Mavi (B)
    private val faceOrder = listOf(Face.U, Face.R, Face.F, Face.D, Face.L, Face.B)
    private val faceLetters = charArrayOf('U', 'R', 'F', 'D', 'L', 'B')
    private val faceAxis = intArrayOf(0, 1, 2, 0, 1, 2)

    private fun colorIndex(color: CubeColor): Int = when (color) {
        CubeColor.WHITE -> 0
        CubeColor.RED -> 1
        CubeColor.GREEN -> 2
        CubeColor.YELLOW -> 3
        CubeColor.ORANGE -> 4
        CubeColor.BLUE -> 5
        CubeColor.GRAY -> 6
    }

    private fun indexColor(index: Int): CubeColor = when (index) {
        0 -> CubeColor.WHITE
        1 -> CubeColor.RED
        2 -> CubeColor.GREEN
        3 -> CubeColor.YELLOW
        4 -> CubeColor.ORANGE
        else -> CubeColor.BLUE
    }

    // Kose konumlari: URF, UFL, ULB, UBR, DFR, DLF, DBL, DRB
    private val cornerFacelets = arrayOf(
        intArrayOf(8, 9, 20), intArrayOf(6, 18, 38), intArrayOf(0, 36, 47), intArrayOf(2, 45, 11),
        intArrayOf(29, 26, 15), intArrayOf(27, 44, 24), intArrayOf(33, 53, 42), intArrayOf(35, 17, 51)
    )
    private val cornerColors = arrayOf(
        intArrayOf(0, 1, 2), intArrayOf(0, 2, 4), intArrayOf(0, 4, 5), intArrayOf(0, 5, 1),
        intArrayOf(3, 2, 1), intArrayOf(3, 4, 2), intArrayOf(3, 5, 4), intArrayOf(3, 1, 5)
    )

    // Kenar konumlari: UR, UF, UL, UB, DR, DF, DL, DB, FR, FL, BL, BR
    private val edgeFacelets = arrayOf(
        intArrayOf(5, 10), intArrayOf(7, 19), intArrayOf(3, 37), intArrayOf(1, 46),
        intArrayOf(32, 16), intArrayOf(28, 25), intArrayOf(30, 43), intArrayOf(34, 52),
        intArrayOf(23, 12), intArrayOf(21, 41), intArrayOf(50, 39), intArrayOf(48, 14)
    )
    private val edgeColors = arrayOf(
        intArrayOf(0, 1), intArrayOf(0, 2), intArrayOf(0, 4), intArrayOf(0, 5),
        intArrayOf(3, 1), intArrayOf(3, 2), intArrayOf(3, 4), intArrayOf(3, 5),
        intArrayOf(2, 1), intArrayOf(2, 4), intArrayOf(5, 4), intArrayOf(5, 1)
    )

    private class Cubie(
        val cp: IntArray, val co: IntArray,
        val ep: IntArray, val eo: IntArray
    )

    // ---- Yuzey (facelet) donusumleri ----

    private fun cubeToFacelets(cube: RubikCube): IntArray {
        val fl = IntArray(54)
        for (f in 0 until 6) {
            val stickers = cube.faces[faceOrder[f]] ?: Array(9) { CubeColor.WHITE }
            for (i in 0 until 9) fl[f * 9 + i] = colorIndex(stickers[i])
        }
        return fl
    }

    private fun faceletsToCube(fl: IntArray): RubikCube {
        val faces = mutableMapOf<Face, Array<CubeColor>>()
        for (f in 0 until 6) {
            faces[faceOrder[f]] = Array(9) { i -> indexColor(fl[f * 9 + i]) }
        }
        return RubikCube(faces)
    }

    private fun cubieToFacelets(cubie: Cubie): IntArray {
        val fl = IntArray(54)
        for (f in 0 until 6) for (i in 0 until 9) fl[f * 9 + i] = f
        for (i in 0 until 8) {
            val c = cubie.cp[i]
            val o = cubie.co[i]
            for (j in 0 until 3) {
                fl[cornerFacelets[i][j]] = cornerColors[c][(j - o + 3) % 3]
            }
        }
        for (i in 0 until 12) {
            val c = cubie.ep[i]
            val o = cubie.eo[i]
            for (j in 0 until 2) {
                fl[edgeFacelets[i][j]] = edgeColors[c][(j + o) % 2]
            }
        }
        return fl
    }

    /** Gecersiz parca veya tekrarlanan parca varsa null doner. */
    private fun faceletsToCubie(fl: IntArray): Cubie? {
        val cp = IntArray(8)
        val co = IntArray(8)
        val seenCorners = BooleanArray(8)
        for (i in 0 until 8) {
            val cols = IntArray(3) { j -> fl[cornerFacelets[i][j]] }
            var found = -1
            for (c in 0 until 8) {
                val home = cornerColors[c]
                if (cols.contains(home[0]) && cols.contains(home[1]) && cols.contains(home[2])) {
                    found = c
                    break
                }
            }
            if (found < 0 || seenCorners[found]) return null
            seenCorners[found] = true
            cp[i] = found
            co[i] = cols.indexOfFirst { it == 0 || it == 3 }
            if (co[i] < 0) return null
        }
        val ep = IntArray(12)
        val eo = IntArray(12)
        val seenEdges = BooleanArray(12)
        for (i in 0 until 12) {
            val cols = IntArray(2) { j -> fl[edgeFacelets[i][j]] }
            var found = -1
            for (c in 0 until 12) {
                val home = edgeColors[c]
                if ((cols[0] == home[0] && cols[1] == home[1]) ||
                    (cols[0] == home[1] && cols[1] == home[0])
                ) {
                    found = c
                    break
                }
            }
            if (found < 0 || seenEdges[found]) return null
            seenEdges[found] = true
            ep[i] = found
            eo[i] = if (cols[0] == edgeColors[found][0]) 0 else 1
        }
        return Cubie(cp, co, ep, eo)
    }

    // ---- Hamle permutasyonlari (geometrik) ----

    private fun faceletCoord(face: Int, index: Int): Pair<IntArray, IntArray> {
        val row = index / 3
        val col = index % 3
        return when (face) {
            0 -> intArrayOf(col - 1, 1, row - 1) to intArrayOf(0, 1, 0)       // U
            1 -> intArrayOf(1, 1 - row, 1 - col) to intArrayOf(1, 0, 0)       // R
            2 -> intArrayOf(col - 1, 1 - row, 1) to intArrayOf(0, 0, 1)       // F
            3 -> intArrayOf(col - 1, -1, 1 - row) to intArrayOf(0, -1, 0)     // D
            4 -> intArrayOf(-1, 1 - row, col - 1) to intArrayOf(-1, 0, 0)     // L
            else -> intArrayOf(1 - col, 1 - row, -1) to intArrayOf(0, 0, -1)  // B
        }
    }

    private fun rotateVec(v: IntArray, face: Int): IntArray {
        val x = v[0]; val y = v[1]; val z = v[2]
        return when (face) {
            0 -> intArrayOf(-z, y, x)   // U
            1 -> intArrayOf(x, z, -y)   // R
            2 -> intArrayOf(y, -x, z)   // F
            3 -> intArrayOf(z, y, -x)   // D
            4 -> intArrayOf(x, -z, y)   // L
            else -> intArrayOf(-y, x, z) // B
        }
    }

    private fun inLayer(pos: IntArray, face: Int): Boolean = when (face) {
        0 -> pos[1] == 1
        1 -> pos[0] == 1
        2 -> pos[2] == 1
        3 -> pos[1] == -1
        4 -> pos[0] == -1
        else -> pos[2] == -1
    }

    private val coords54: Array<Pair<IntArray, IntArray>> by lazy {
        Array(54) { i -> faceletCoord(i / 9, i % 9) }
    }
    private val indexByCoord: Map<String, Int> by lazy {
        val map = HashMap<String, Int>()
        for (i in 0 until 54) {
            val (p, n) = coords54[i]
            map["${p[0]},${p[1]},${p[2]}|${n[0]},${n[1]},${n[2]}"] = i
        }
        map
    }

    /** Donus yonu [face] gibi olan ve [inLayerFn] katmanindaki permutasyon. */
    private fun layerPerm(face: Int, inLayerFn: (IntArray) -> Boolean): IntArray {
        val perm = IntArray(54) { it }
        for (src in 0 until 54) {
            val (p, n) = coords54[src]
            if (inLayerFn(p)) {
                val p2 = rotateVec(p, face)
                val n2 = rotateVec(n, face)
                val dest = indexByCoord[
                    "${p2[0]},${p2[1]},${p2[2]}|${n2[0]},${n2[1]},${n2[2]}"]!!
                perm[dest] = src
            }
        }
        return perm
    }

    /** perm[face][hedef] = kaynak */
    private val facePerms: Array<IntArray> by lazy {
        Array(6) { face -> layerPerm(face) { p -> inLayer(p, face) } }
    }

    /**
     * Orta dilim hamleleri: M (x=0, L yonunde), E (y=0, D yonunde),
     * S (z=0, F yonunde). Merkezler de doner; cozucu normalize
     * ettigi icin dilim sonrasi otomatik cozum yine calisir.
     */
    private val slicePerms: Map<Char, IntArray> by lazy {
        mapOf(
            'M' to layerPerm(4) { p -> p[0] == 0 },
            'E' to layerPerm(3) { p -> p[1] == 0 },
            'S' to layerPerm(2) { p -> p[2] == 0 }
        )
    }

    private fun permForMove(move: String): IntArray? {
        if (move.isEmpty()) return null
        val base = slicePerms[move[0]] ?: run {
            val face = faceLetters.indexOf(move[0])
            if (face < 0) return null
            facePerms[face]
        }
        val power = when {
            move.contains("2") -> 2
            move.contains("'") -> 3
            else -> 1
        }
        var current = IntArray(54) { it }
        repeat(power) {
            val next = IntArray(54)
            for (i in 0 until 54) next[i] = current[base[i]]
            current = next
        }
        return current
    }

    /** moveIndex: face * 3 + (power - 1); power 1 = saat yonu, 2 = yarim, 3 = ters */
    private fun applyMoveToFacelets(fl: IntArray, moveIndex: Int): IntArray {
        val perm = facePerms[moveIndex / 3]
        var current = fl
        repeat(moveIndex % 3 + 1) {
            val next = IntArray(54)
            for (i in 0 until 54) next[i] = current[perm[i]]
            current = next
        }
        return current
    }

    /**
     * Hamlenin etiket permutasyonu: sonuc[hedef] = kaynak.
     * Etiket sirasi yuz sirasiyla (U, R, F, D, L, B) her yuzde 9 kare.
     * Animasyonda her parcanin nereden nereye gittigini izlemek icin.
     */
    fun movePermutation(move: String): IntArray =
        permForMove(move) ?: IntArray(54) { it }

    /** "R", "U'", "F2", "M", "E'", "S2" gibi bir hamleyi kupa uygular. */
    fun applyMove(cube: RubikCube, move: String): RubikCube {
        val perm = permForMove(move) ?: return cube
        val fl = cubeToFacelets(cube)
        return faceletsToCube(IntArray(54) { i -> fl[perm[i]] })
    }

    // ---- Koordinatlar ----

    private fun twistCoord(co: IntArray): Int {
        var v = 0
        for (i in 0 until 7) v = v * 3 + co[i]
        return v
    }

    private fun twistDecode(v: Int): IntArray {
        val co = IntArray(8)
        var rest = v
        for (i in 6 downTo 0) {
            co[i] = rest % 3
            rest /= 3
        }
        co[7] = (3 - co.sum() % 3) % 3
        return co
    }

    private fun flipCoord(eo: IntArray): Int {
        var v = 0
        for (i in 0 until 11) v = v * 2 + eo[i]
        return v
    }

    private fun flipDecode(v: Int): IntArray {
        val eo = IntArray(12)
        var rest = v
        for (i in 10 downTo 0) {
            eo[i] = rest % 2
            rest /= 2
        }
        eo[11] = eo.sum() % 2
        return eo
    }

    private fun comb(n: Int, k: Int): Int {
        if (k < 0 || k > n) return 0
        var result = 1
        for (i in 1..k) result = result * (n - k + i) / i
        return result
    }

    private fun sliceCoord(ep: IntArray): Int {
        var v = 0
        var k = 0
        for (i in 0 until 12) {
            if (ep[i] >= 8) {
                k++
                v += comb(i, k)
            }
        }
        return v
    }

    private fun sliceDecode(v: Int): IntArray {
        val positions = IntArray(4)
        var rest = v
        for (k in 3 downTo 0) {
            var p = k
            while (comb(p + 1, k + 1) <= rest) p++
            positions[k] = p
            rest -= comb(p, k + 1)
        }
        val ep = IntArray(12)
        var sliceCubie = 8
        var udCubie = 0
        for (i in 0 until 12) {
            ep[i] = if (positions.contains(i)) sliceCubie++ else udCubie++
        }
        return ep
    }

    private fun permCoord(p: IntArray): Int {
        var v = 0
        for (i in p.indices) {
            var cnt = 0
            for (j in i + 1 until p.size) if (p[j] < p[i]) cnt++
            v = v * (p.size - i) + cnt
        }
        return v
    }

    private fun permDecode(v: Int, n: Int, offset: Int): IntArray {
        val elems = (offset until offset + n).toMutableList()
        val result = IntArray(n)
        var rest = v
        for (i in 0 until n) {
            var factorial = 1
            for (f in 2..(n - 1 - i)) factorial *= f
            val idx = rest / factorial
            rest %= factorial
            result[i] = elems.removeAt(idx)
        }
        return result
    }

    private val sliceGoal: Int = sliceCoord(IntArray(12) { it })

    // ---- Tablolar ----

    private class Tables(
        val twistMove: Array<IntArray>,
        val flipMove: Array<IntArray>,
        val sliceMove: Array<IntArray>,
        val cornerMove: Array<IntArray>,
        val udEdgeMove: Array<IntArray>,
        val slicePermMove: Array<IntArray>,
        val pruneTwistSlice: ByteArray,
        val pruneFlipSlice: ByteArray,
        val pruneCornerSlice: ByteArray,
        val pruneUdEdgeSlice: ByteArray
    )

    private val phase2Moves = intArrayOf(
        0, 1, 2,       // U, U2, U'
        4,             // R2
        7,             // F2
        9, 10, 11,     // D, D2, D'
        13,            // L2
        16             // B2
    )

    private val tables: Tables by lazy { buildTables() }

    private fun buildTables(): Tables {
        val identityCorners = IntArray(8) { it }
        val identityEdges = IntArray(12) { it }
        val zeroCo = IntArray(8)
        val zeroEo = IntArray(12)

        val twistMove = Array(2187) { IntArray(18) }
        for (v in 0 until 2187) {
            val fl = cubieToFacelets(Cubie(identityCorners, twistDecode(v), identityEdges, zeroEo))
            for (m in 0 until 18) {
                twistMove[v][m] = twistCoord(faceletsToCubie(applyMoveToFacelets(fl, m))!!.co)
            }
        }
        val flipMove = Array(2048) { IntArray(18) }
        for (v in 0 until 2048) {
            val fl = cubieToFacelets(Cubie(identityCorners, zeroCo, identityEdges, flipDecode(v)))
            for (m in 0 until 18) {
                flipMove[v][m] = flipCoord(faceletsToCubie(applyMoveToFacelets(fl, m))!!.eo)
            }
        }
        val sliceMove = Array(495) { IntArray(18) }
        for (v in 0 until 495) {
            val fl = cubieToFacelets(Cubie(identityCorners, zeroCo, sliceDecode(v), zeroEo))
            for (m in 0 until 18) {
                sliceMove[v][m] = sliceCoord(faceletsToCubie(applyMoveToFacelets(fl, m))!!.ep)
            }
        }
        val cornerMove = Array(40320) { IntArray(18) }
        for (v in 0 until 40320) {
            val fl = cubieToFacelets(Cubie(permDecode(v, 8, 0), zeroCo, identityEdges, zeroEo))
            for (m in 0 until 18) {
                cornerMove[v][m] = permCoord(faceletsToCubie(applyMoveToFacelets(fl, m))!!.cp)
            }
        }
        val udEdgeMove = Array(40320) { IntArray(18) }
        for (v in 0 until 40320) {
            val ep = permDecode(v, 8, 0) + intArrayOf(8, 9, 10, 11)
            val fl = cubieToFacelets(Cubie(identityCorners, zeroCo, ep, zeroEo))
            for (m in 0 until 18) {
                val ep2 = faceletsToCubie(applyMoveToFacelets(fl, m))!!.ep
                if ((0 until 8).all { ep2[it] < 8 }) {
                    udEdgeMove[v][m] = permCoord(ep2.copyOfRange(0, 8))
                }
            }
        }
        val slicePermMove = Array(24) { IntArray(18) }
        for (v in 0 until 24) {
            val ep = IntArray(8) { it } + permDecode(v, 4, 8)
            val fl = cubieToFacelets(Cubie(identityCorners, zeroCo, ep, zeroEo))
            for (m in 0 until 18) {
                val ep2 = faceletsToCubie(applyMoveToFacelets(fl, m))!!.ep
                if ((8 until 12).all { ep2[it] >= 8 }) {
                    slicePermMove[v][m] = permCoord(IntArray(4) { ep2[8 + it] - 8 })
                }
            }
        }

        val allMoves = IntArray(18) { it }
        return Tables(
            twistMove, flipMove, sliceMove, cornerMove, udEdgeMove, slicePermMove,
            bfsPrune(2187, twistMove, 495, sliceMove, 0, sliceGoal, allMoves),
            bfsPrune(2048, flipMove, 495, sliceMove, 0, sliceGoal, allMoves),
            bfsPrune(40320, cornerMove, 24, slicePermMove, 0, 0, phase2Moves),
            bfsPrune(40320, udEdgeMove, 24, slicePermMove, 0, 0, phase2Moves)
        )
    }

    private fun bfsPrune(
        sizeA: Int, moveA: Array<IntArray>,
        sizeB: Int, moveB: Array<IntArray>,
        goalA: Int, goalB: Int,
        moves: IntArray
    ): ByteArray {
        val dist = ByteArray(sizeA * sizeB) { -1 }
        val queue = IntArray(sizeA * sizeB)
        var head = 0
        var tail = 0
        val start = goalA * sizeB + goalB
        dist[start] = 0
        queue[tail++] = start
        while (head < tail) {
            val cur = queue[head++]
            val d = dist[cur]
            val a = cur / sizeB
            val b = cur % sizeB
            for (m in moves) {
                val idx = moveA[a][m] * sizeB + moveB[b][m]
                if (dist[idx] < 0) {
                    dist[idx] = (d + 1).toByte()
                    queue[tail++] = idx
                }
            }
        }
        return dist
    }

    // ---- Dogrulama ----

    /** Hata varsa Turkce aciklama, kup gecerliyse null doner. */
    fun validate(cube: RubikCube): String? {
        for (face in Face.values()) {
            cube.faces[face] ?: return "Eksik yüz var."
        }
        // Merkezler secilen yonde olabilir; standart duzenin
        // dondurulmus hali olmalari yeterli. Sonra kup standart
        // yone normalize edilip kontroller oyle yapilir.
        if (cube.faces.values.any { stickers -> stickers.any { it == CubeColor.GRAY } }) {
            return "Boyanmamış kareler var; bütün kareleri doldurun."
        }
        val normalized = CubeOrientation.normalize(cube)
            ?: return "Merkez renkleri standart düzene uymuyor. " +
                "Karşıt çiftler Beyaz-Sarı, Kırmızı-Turuncu, Yeşil-Mavi olmalı; " +
                "küpü tutuşunuza göre üst ve ön merkez seçimini kontrol edin."
        val fl = cubeToFacelets(normalized)
        val counts = IntArray(6)
        for (c in fl) counts[c]++
        for (c in 0 until 6) {
            if (counts[c] != 9) {
                return "Her renkten tam 9 kare olmalı. " +
                    "${indexColor(c).displayName}: ${counts[c]} kare var."
            }
        }
        val cubie = faceletsToCubie(fl)
            ?: return "Geçersiz veya tekrarlanan köşe/kenar parçası var. " +
                "Renkleri kontrol edin; böyle bir küp fiziksel olarak olamaz."
        if (cubie.co.sum() % 3 != 0) {
            return "Bir köşe yerinde dönmüş görünüyor; bu küp fiziksel olarak çözülemez."
        }
        if (cubie.eo.sum() % 2 != 0) {
            return "Bir kenar ters dönmüş görünüyor; bu küp fiziksel olarak çözülemez."
        }
        if (permParity(cubie.cp) != permParity(cubie.ep)) {
            return "İki parça yer değiştirmiş görünüyor (parite hatası); " +
                "bu küp fiziksel olarak çözülemez."
        }
        return null
    }

    private fun permParity(p: IntArray): Int {
        var inversions = 0
        for (i in p.indices) {
            for (j in i + 1 until p.size) {
                if (p[j] < p[i]) inversions++
            }
        }
        return inversions % 2
    }

    // ---- Cozum ----

    private fun allowed(move: Int, prev: Int): Boolean {
        if (prev < 0) return true
        val face = move / 3
        val prevFace = prev / 3
        if (face == prevFace) return false
        if (faceAxis[face] == faceAxis[prevFace] && face < prevFace) return false
        return true
    }

    /**
     * Gecerli bir kup icin hamle listesi doner ("R", "U'", "F2" gibi).
     * Kup zaten cozulmusse bos liste doner. Gecersiz kupte null doner.
     */
    fun solve(cube: RubikCube): List<String>? {
        // Secilen yondeki kup standart yone cevrilir; hamleler
        // yuzlere gore oldugu icin cozum aynen gecerlidir.
        val normalized = CubeOrientation.normalize(cube) ?: return null
        val fl = cubeToFacelets(normalized)
        val cubie = faceletsToCubie(fl) ?: return null
        if (cube.isSolved()) return emptyList()

        val t = tables
        val phase1 = solvePhase1(
            t,
            twistCoord(cubie.co), flipCoord(cubie.eo), sliceCoord(cubie.ep)
        ) ?: return null

        var state = fl
        for (m in phase1) state = applyMoveToFacelets(state, m)
        val mid = faceletsToCubie(state) ?: return null

        val phase2 = solvePhase2(
            t,
            permCoord(mid.cp),
            permCoord(mid.ep.copyOfRange(0, 8)),
            permCoord(IntArray(4) { mid.ep[8 + it] - 8 })
        ) ?: return null

        // Faz sinirinda ayni yuz art arda gelirse birlestir
        val merged = mutableListOf<Int>()
        for (m in phase1 + phase2) {
            var current = m
            while (merged.isNotEmpty() && merged.last() / 3 == current / 3) {
                val totalPower = (merged.last() % 3 + 1 + current % 3 + 1) % 4
                merged.removeAt(merged.lastIndex)
                if (totalPower == 0) {
                    current = -1
                    break
                }
                current = (m / 3) * 3 + totalPower - 1
            }
            if (current >= 0) merged.add(current)
        }
        return merged.map { m ->
            val suffix = when (m % 3) {
                0 -> ""
                1 -> "2"
                else -> "'"
            }
            "${faceLetters[m / 3]}$suffix"
        }
    }

    private fun solvePhase1(t: Tables, twist: Int, flip: Int, slice: Int): List<Int>? {
        for (depth in 0..12) {
            val solution = mutableListOf<Int>()
            if (dfsPhase1(t, twist, flip, slice, depth, -1, solution)) {
                return solution
            }
        }
        return null
    }

    private fun dfsPhase1(
        t: Tables, twist: Int, flip: Int, slice: Int,
        remaining: Int, prev: Int, solution: MutableList<Int>
    ): Boolean {
        if (remaining == 0) {
            return twist == 0 && flip == 0 && slice == sliceGoal
        }
        val h = maxOf(
            t.pruneTwistSlice[twist * 495 + slice].toInt(),
            t.pruneFlipSlice[flip * 495 + slice].toInt()
        )
        if (h > remaining) return false
        for (m in 0 until 18) {
            if (!allowed(m, prev)) continue
            solution.add(m)
            if (dfsPhase1(
                    t, t.twistMove[twist][m], t.flipMove[flip][m], t.sliceMove[slice][m],
                    remaining - 1, m, solution
                )
            ) return true
            solution.removeAt(solution.lastIndex)
        }
        return false
    }

    private fun solvePhase2(t: Tables, corner: Int, udEdge: Int, slicePerm: Int): List<Int>? {
        for (depth in 0..18) {
            val solution = mutableListOf<Int>()
            if (dfsPhase2(t, corner, udEdge, slicePerm, depth, -1, solution)) {
                return solution
            }
        }
        return null
    }

    private fun dfsPhase2(
        t: Tables, corner: Int, udEdge: Int, slicePerm: Int,
        remaining: Int, prev: Int, solution: MutableList<Int>
    ): Boolean {
        if (remaining == 0) {
            return corner == 0 && udEdge == 0 && slicePerm == 0
        }
        val h = maxOf(
            t.pruneCornerSlice[corner * 24 + slicePerm].toInt(),
            t.pruneUdEdgeSlice[udEdge * 24 + slicePerm].toInt()
        )
        if (h > remaining) return false
        for (m in phase2Moves) {
            if (!allowed(m, prev)) continue
            solution.add(m)
            if (dfsPhase2(
                    t, t.cornerMove[corner][m], t.udEdgeMove[udEdge][m],
                    t.slicePermMove[slicePerm][m], remaining - 1, m, solution
                )
            ) return true
            solution.removeAt(solution.lastIndex)
        }
        return false
    }
}
