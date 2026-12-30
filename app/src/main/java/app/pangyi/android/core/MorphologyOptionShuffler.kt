package app.pangyi.android.core

data class ShuffledMorphologyOption(
    val id: String,
    val canonicalIndex: Int,
    val text: String
)

/**
 * Deterministic per-round, per-question option shuffler with stable option IDs.
 * Breaks fixed cyclic answerIndex patterns while guaranteeing identical option order
 * across recomposition, rotation, backgrounding, and process restoration within the same round.
 */
object MorphologyOptionShuffler {

    fun stableOptionId(questionId: String, canonicalIndex: Int): String =
        "$questionId#opt-$canonicalIndex"

    fun correctOptionId(question: MorphologyQuestion): String =
        stableOptionId(question.id, question.answerIndex)

    fun isCorrectSelection(question: MorphologyQuestion, selectedOptionId: String): Boolean =
        selectedOptionId == correctOptionId(question)

    fun correctOptionText(question: MorphologyQuestion): String =
        question.options.getOrElse(question.answerIndex) { "" }

    fun shuffleOptions(question: MorphologyQuestion, roundSeed: Long): List<ShuffledMorphologyOption> {
        val count = question.options.size
        if (count <= 1) {
            return question.options.mapIndexed { idx, text ->
                ShuffledMorphologyOption(
                    id = stableOptionId(question.id, idx),
                    canonicalIndex = idx,
                    text = text
                )
            }
        }
        val order = optionOrder(question.id, count, roundSeed)
        return order.map { canonicalIdx ->
            ShuffledMorphologyOption(
                id = stableOptionId(question.id, canonicalIdx),
                canonicalIndex = canonicalIdx,
                text = question.options[canonicalIdx]
            )
        }
    }

    fun optionOrder(questionId: String, optionCount: Int, roundSeed: Long): List<Int> {
        if (optionCount <= 1) return (0 until optionCount).toList()
        var fnv = -3750763034362895579L // 0xcbf29ce484222325u
        for (b in questionId.toByteArray(Charsets.UTF_8)) {
            fnv = fnv xor (b.toLong() and 0xFFL)
            fnv *= 1099511628211L // 0x100000001b3
        }
        var state = roundSeed xor fnv xor 0x517cc1b727220a95L
        if (state == 0L) state = 1L

        val indices = MutableList(optionCount) { it }
        for (i in optionCount - 1 downTo 1) {
            state += -7046029254386353131L // 0x9E3779B97F4A7C15u
            var z = state
            z = (z xor (z ushr 30)) * -4658895280553007687L
            z = (z xor (z ushr 27)) * -7723592293110705685L
            z = z xor (z ushr 31)
            val j = (java.lang.Long.remainderUnsigned(z, (i + 1).toLong())).toInt()
            val tmp = indices[i]
            indices[i] = indices[j]
            indices[j] = tmp
        }
        return indices
    }
}
