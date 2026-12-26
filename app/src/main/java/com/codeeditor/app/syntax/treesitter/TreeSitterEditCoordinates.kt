package com.codeeditor.app.syntax.treesitter

/** Coordinates for the Android Tree-sitter binding, whose input buffer is UTF-16LE. */
internal object TreeSitterEditCoordinates {
    data class EditRange(
        val startUtf16: Int,
        val oldEndUtf16: Int,
        val newEndUtf16: Int,
        val startPoint: Pair<Int, Int>,
        val oldEndPoint: Pair<Int, Int>,
        val newEndPoint: Pair<Int, Int>
    ) {
        val startByte: Int get() = startUtf16 * 2
        val oldEndByte: Int get() = oldEndUtf16 * 2
        val newEndByte: Int get() = newEndUtf16 * 2
    }

    /** Produces one valid contiguous edit spanning all changed regions. */
    fun calculate(oldSource: String, newSource: String): EditRange {
        var prefix = 0
        val commonLimit = minOf(oldSource.length, newSource.length)
        while (prefix < commonLimit && oldSource[prefix] == newSource[prefix]) prefix++
        if (prefix > 0 && prefix < oldSource.length && Character.isLowSurrogate(oldSource[prefix])) prefix--
        if (prefix > 0 && prefix < newSource.length && Character.isLowSurrogate(newSource[prefix])) prefix--

        var suffix = 0
        while (suffix < oldSource.length - prefix && suffix < newSource.length - prefix &&
            oldSource[oldSource.lastIndex - suffix] == newSource[newSource.lastIndex - suffix]) suffix++
        val oldSuffixStart = oldSource.length - suffix
        val newSuffixStart = newSource.length - suffix
        if (suffix > 0 && oldSuffixStart < oldSource.length && Character.isLowSurrogate(oldSource[oldSuffixStart])) suffix--
        if (suffix > 0 && newSuffixStart < newSource.length && Character.isLowSurrogate(newSource[newSuffixStart])) suffix--

        val oldEnd = oldSource.length - suffix
        val newEnd = newSource.length - suffix
        return EditRange(
            startUtf16 = prefix,
            oldEndUtf16 = oldEnd,
            newEndUtf16 = newEnd,
            startPoint = pointAt(oldSource, prefix),
            oldEndPoint = pointAt(oldSource, oldEnd),
            newEndPoint = pointAt(newSource, newEnd)
        )
    }

    fun pointAt(source: String, utf16Offset: Int): Pair<Int, Int> {
        val safe = utf16Offset.coerceIn(0, source.length)
        var row = 0
        var lastNewline = -1
        for (i in 0 until safe) {
            if (source[i] == '\n') {
                row++
                lastNewline = i
            }
        }
        return row to ((safe - lastNewline - 1) * 2)
    }

    fun utf16ByteToUtf16Map(source: String): IntArray {
        val map = IntArray(source.length * 2 + 1)
        for (i in 0..source.length) {
            val byteOffset = i * 2
            map[byteOffset] = i
            if (byteOffset + 1 < map.size) map[byteOffset + 1] = i
        }
        return map
    }
}
