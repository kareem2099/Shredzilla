package com.FreeRave.shredzilla.community

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Compact, zero-dependency ISO/IEC 18004 Byte-mode QR code encoder (Versions 1..6, Error Correction
 * Level M). Covers payloads up to 106 UTF-8 bytes — plenty for `https://dotsuite.dev/split/XXXXXX`.
 */
object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val numBlocks: Int,
        val alignmentCenters: IntArray
    ) {
        val size: Int get() = 17 + version * 4
        val dataCodewords: Int get() = totalCodewords - ecCodewordsPerBlock * numBlocks
        val maxByteCapacity: Int get() = dataCodewords - 2 // 4-bit mode + 8-bit length + 4-bit terminator
    }

    // Standard ISO/IEC 18004 Level M specs for Versions 1..6 (all have uniform block sizes)
    private val SPECS = listOf(
        VersionSpec(1, 26, 10, 1, intArrayOf()),
        VersionSpec(2, 44, 16, 1, intArrayOf(6, 18)),
        VersionSpec(3, 70, 26, 1, intArrayOf(6, 22)),
        VersionSpec(4, 100, 18, 2, intArrayOf(6, 26)),
        VersionSpec(5, 134, 24, 2, intArrayOf(6, 30)),
        VersionSpec(6, 172, 16, 4, intArrayOf(6, 34))
    )

    // Precomputed GF(256) log/exp tables with primitive polynomial 0x11D
    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if (x >= 256) x = x xor 0x11D
        }
        for (i in 255 until 512) gfExp[i] = gfExp[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else gfExp[gfLog[a] + gfLog[b]]

    private fun reedSolomonDivisor(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = gfExp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun reedSolomonRemainder(data: IntArray, ecLen: Int): IntArray {
        val divisor = reedSolomonDivisor(ecLen)
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecLen - 1)
            rem[ecLen - 1] = 0
            for (i in 0 until ecLen) {
                rem[i] = rem[i] xor gfMul(divisor[i + 1], factor)
            }
        }
        return rem
    }

    /** Encodes [text] into a square boolean matrix (`true` = dark module). */
    fun encode(text: String): Array<BooleanArray> {
        val payload = text.toByteArray(Charsets.UTF_8)
        val spec = SPECS.firstOrNull { payload.size <= it.maxByteCapacity }
            ?: throw IllegalArgumentException("QR payload too long (${payload.size} bytes)")

        val bits = mutableListOf<Int>()
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }
        // Byte mode (0100) + 8-bit character count (Versions 1..9) + payload bytes
        appendBits(0b0100, 4)
        appendBits(payload.size, 8)
        for (b in payload) appendBits(b.toInt() and 0xFF, 8)

        val capacityBits = spec.dataCodewords * 8
        repeat(minOf(4, capacityBits - bits.size)) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bits.size < capacityBits) {
            appendBits(padBytes[padIdx % 2], 8)
            padIdx++
        }

        val dataCodewords = IntArray(spec.dataCodewords) { i ->
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[i * 8 + b]
            v
        }

        // Split into uniform blocks, compute EC, and interleave
        val blockLen = spec.dataCodewords / spec.numBlocks
        val dataBlocks = Array(spec.numBlocks) { b ->
            dataCodewords.copyOfRange(b * blockLen, (b + 1) * blockLen)
        }
        val ecBlocks = Array(spec.numBlocks) { b ->
            reedSolomonRemainder(dataBlocks[b], spec.ecCodewordsPerBlock)
        }

        val finalCodewords = IntArray(spec.totalCodewords)
        var outIdx = 0
        for (i in 0 until blockLen) {
            for (b in 0 until spec.numBlocks) finalCodewords[outIdx++] = dataBlocks[b][i]
        }
        for (i in 0 until spec.ecCodewordsPerBlock) {
            for (b in 0 until spec.numBlocks) finalCodewords[outIdx++] = ecBlocks[b][i]
        }

        val size = spec.size
        val baseModules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        fun setFunction(x: Int, y: Int, dark: Boolean) {
            baseModules[y][x] = dark
            isFunction[y][x] = true
        }

        // Timing patterns
        for (i in 0 until size) {
            setFunction(6, i, i % 2 == 0)
            setFunction(i, 6, i % 2 == 0)
        }

        // Finder patterns + separators
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val x = cx + dx
                    val y = cy + dy
                    if (x in 0 until size && y in 0 until size) {
                        val dist = maxOf(abs(dx), abs(dy))
                        setFunction(x, y, dist != 2 && dist != 4)
                    }
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (cy in centers) {
            for (cx in centers) {
                val overlapsFinder = (cx == 6 && cy == 6) ||
                    (cx == 6 && cy == size - 7) ||
                    (cx == size - 7 && cy == 6)
                if (!overlapsFinder) {
                    for (dy in -2..2) {
                        for (dx in -2..2) {
                            setFunction(cx + dx, cy + dy, maxOf(abs(dx), abs(dy)) != 1)
                        }
                    }
                }
            }
        }

        // Reserve format info strips + dark module
        for (i in 0..8) {
            if (i != 6) {
                setFunction(8, i, false)
                setFunction(i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunction(size - 1 - i, 8, false)
            setFunction(8, size - 1 - i, false)
        }
        setFunction(8, size - 8, true) // Dark module

        // Place data bits in standard zig-zag order
        var bitIdx = 0
        val totalBits = finalCodewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right--
            for (vert in 0 until size) {
                val upward = ((right + 1) and 2) == 0
                val y = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    if (!isFunction[y][x]) {
                        val dark = bitIdx < totalBits &&
                            ((finalCodewords[bitIdx ushr 3] ushr (7 - (bitIdx and 7))) and 1) != 0
                        baseModules[y][x] = dark
                        bitIdx++
                    }
                }
            }
            right -= 2
        }

        // Evaluate all 8 mask patterns and pick the lowest-penalty matrix
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestMatrix = baseModules
        for (mask in 0..7) {
            val candidate = Array(size) { y ->
                BooleanArray(size) { x ->
                    val bit = baseModules[y][x]
                    if (isFunction[y][x]) bit else bit xor maskCondition(mask, x, y)
                }
            }
            drawFormatBits(candidate, mask)
            val penalty = computePenalty(candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestMatrix = candidate
            }
        }
        drawFormatBits(bestMatrix, bestMask)
        return bestMatrix
    }

    private fun maskCondition(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> ((y / 2) + (x / 3)) % 2 == 0
        5 -> (x * y) % 2 + (x * y) % 3 == 0
        6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
        else -> (((x + y) % 2) + ((x * y) % 3)) % 2 == 0
    }

    // Format bits for Error Correction Level M (format indicator = 00) + 3-bit mask, BCH(15,5) + 0x5412 mask
    private fun drawFormatBits(m: Array<BooleanArray>, mask: Int) {
        val data = (0b00 shl 3) or mask
        var rem = data
        repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
        val bits = ((data shl 10) or rem) xor 0x5412
        val size = m.size

        for (i in 0..5) m[i][8] = ((bits ushr i) and 1) != 0
        m[7][8] = ((bits ushr 6) and 1) != 0
        m[8][8] = ((bits ushr 7) and 1) != 0
        m[8][7] = ((bits ushr 8) and 1) != 0
        for (i in 9..14) m[8][14 - i] = ((bits ushr i) and 1) != 0

        for (i in 0..7) m[8][size - 1 - i] = ((bits ushr i) and 1) != 0
        for (i in 8..14) m[size - 15 + i][8] = ((bits ushr i) and 1) != 0
        m[size - 8][8] = true
    }

    private fun computePenalty(m: Array<BooleanArray>): Int {
        val n = m.size
        var penalty = 0
        // Rule 1: adjacent same-color modules in rows & columns
        for (y in 0 until n) {
            var run = 1
            for (x in 1 until n) {
                if (m[y][x] == m[y][x - 1]) {
                    run++
                    if (run == 5) penalty += 3 else if (run > 5) penalty += 1
                } else run = 1
            }
        }
        for (x in 0 until n) {
            var run = 1
            for (y in 1 until n) {
                if (m[y][x] == m[y - 1][x]) {
                    run++
                    if (run == 5) penalty += 3 else if (run > 5) penalty += 1
                } else run = 1
            }
        }
        // Rule 2: 2x2 blocks of same color
        for (y in 0 until n - 1) {
            for (x in 0 until n - 1) {
                val c = m[y][x]
                if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) penalty += 3
            }
        }
        // Rule 4: balance of dark modules
        var dark = 0
        for (row in m) for (cell in row) if (cell) dark++
        val pct = (dark * 100) / (n * n)
        penalty += (abs(pct - 50) / 5) * 10
        return penalty
    }
}

/** High-contrast QR code card with standard 4-module quiet zone for instant camera scanning. */
@Composable
fun GlassQrCard(
    payload: String,
    modifier: Modifier = Modifier,
    size: Dp = 204.dp
) {
    val matrix = remember(payload) { runCatching { QrCodeGenerator.encode(payload) }.getOrNull() }
    if (matrix == null) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .padding(14.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().aspectRatio(1f)) {
            val count = matrix.size
            val cell = this.size.minDimension / count
            for (y in 0 until count) {
                val row = matrix[y]
                for (x in 0 until count) {
                    if (row[x]) {
                        drawRect(
                            color = Color(0xFF0E1117),
                            topLeft = Offset(x * cell, y * cell),
                            size = Size(cell + 0.5f, cell + 0.5f)
                        )
                    }
                }
            }
        }
    }
}
