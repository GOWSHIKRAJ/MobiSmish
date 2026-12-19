package com.mobismish.app.detect

import java.nio.ByteBuffer

/**
 * Splits text into the word pieces the model knows and returns their numbers (a SentencePiece
 * "unigram" tokenizer). Every piece has a score; of all ways to split a word, the one with the
 * highest total score is used.
 *
 * The vocabulary is written by ml/scripts/export_to_app.py: pieces in alphabetical order, stored
 * in plain arrays because building a map of 65,536 strings took seconds on a budget phone.
 */
class Tokenizer(vocabulary: ByteArray, private val prefix: String, private val maxTokens: Int) {
    /** Piece number i is letters[starts[i]] until letters[starts[i + 1]]. */
    private val starts: IntArray
    private val ids: IntArray
    private val scores: FloatArray
    private val letters: CharArray
    private val longestPiece: Int
    private val unknownScore: Double

    init {
        val buffer = ByteBuffer.wrap(vocabulary)
        val count = buffer.int
        starts = IntArray(count + 1).also { buffer.asIntBuffer().get(it) }
        buffer.position(buffer.position() + starts.size * Int.SIZE_BYTES)
        ids = IntArray(count).also { buffer.asIntBuffer().get(it) }
        buffer.position(buffer.position() + count * Int.SIZE_BYTES)
        scores = FloatArray(count).also { buffer.asFloatBuffer().get(it) }
        buffer.position(buffer.position() + count * Float.SIZE_BYTES)
        letters = CharArray(starts[count]).also { buffer.asCharBuffer().get(it) }
        var longest = 0
        for (i in 0 until count) longest = maxOf(longest, starts[i + 1] - starts[i])
        longestPiece = longest
        unknownScore = scores.min() - UNKNOWN_PENALTY
    }

    /** [text] must already be cleaned by [TextCleaner]. */
    fun encode(text: String): LongArray {
        val result = ArrayList<Long>(maxTokens)
        result += START
        for (word in "$prefix ${withoutControlCharacters(text)}".split(' ')) {
            if (word.isEmpty()) continue
            addWord("$WORD_START$word", result)
            if (result.size >= maxTokens) break
        }
        while (result.size >= maxTokens) result.removeAt(result.lastIndex)
        result += END
        return result.toLongArray()
    }

    /** What the model's own clean-up still changes after [TextCleaner]. */
    private fun withoutControlCharacters(text: String): String = buildString(text.length) {
        for (c in text) {
            when {
                c == WORD_START || c == '�' || c == ' ' -> append(' ')
                c < ' ' || c == '\u007F' || c == '\u008F' || c == '\u009F' -> Unit
                else -> append(c)
            }
        }
    }

    private fun addWord(word: String, result: MutableList<Long>) {
        val length = word.length
        val best = DoubleArray(length + 1) { Double.NEGATIVE_INFINITY }
        val from = IntArray(length + 1)
        val piece = IntArray(length + 1)
        best[0] = 0.0

        var start = 0
        while (start < length) {
            val next = start + Character.charCount(word.codePointAt(start))
            var singleFound = false
            for (end in next..minOf(length, start + longestPiece)) {
                val found = find(word, start, end)
                if (found < 0) continue
                if (end == next) singleFound = true
                val score = best[start] + scores[found]
                if (score > best[end]) {
                    best[end] = score
                    from[end] = start
                    piece[end] = ids[found]
                }
            }
            if (!singleFound && best[start] + unknownScore > best[next]) {
                best[next] = best[start] + unknownScore
                from[next] = start
                piece[next] = UNKNOWN
            }
            start = next
        }

        val pieces = ArrayList<Int>()
        var end = length
        while (end > 0) {
            // Neighbouring unknown characters become one unknown token.
            if (piece[end] != UNKNOWN || pieces.lastOrNull() != UNKNOWN) pieces += piece[end]
            end = from[end]
        }
        pieces.asReversed().forEach { result += it.toLong() }
    }

    /** Binary search for word[start, end) in the sorted pieces; -1 if it is not there. */
    private fun find(word: String, start: Int, end: Int): Int {
        var low = 0
        var high = ids.size - 1
        while (low <= high) {
            val middle = (low + high) ushr 1
            val order = compare(middle, word, start, end)
            when {
                order < 0 -> low = middle + 1
                order > 0 -> high = middle - 1
                else -> return middle
            }
        }
        return -1
    }

    private fun compare(index: Int, word: String, start: Int, end: Int): Int {
        val pieceStart = starts[index]
        val pieceLength = starts[index + 1] - pieceStart
        for (i in 0 until minOf(pieceLength, end - start)) {
            val difference = letters[pieceStart + i].code - word[start + i].code
            if (difference != 0) return difference
        }
        return pieceLength - (end - start)
    }

    private companion object {
        const val START = 0L
        const val END = 2L
        const val UNKNOWN = 3
        const val UNKNOWN_PENALTY = 10.0
        const val WORD_START = '▁'
    }
}
