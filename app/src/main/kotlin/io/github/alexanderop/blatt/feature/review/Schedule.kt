package io.github.alexanderop.blatt.feature.review

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

const val DAY = 86_400_000L

enum class Mode(val label: String) {
    MIXED("Mixed directions"), ENGLISH("German → English"), GERMAN("English → German")
}

enum class Rating(val label: String) { AGAIN("Again"), HARD("Hard"), GOOD("Good"), EASY("Easy") }

@Serializable
data class Track(val due: Long = 0, val days: Int = 0, val last: Long = 0) {
    fun interval(rating: Rating): Int = when (rating) {
        Rating.AGAIN -> 0
        Rating.HARD -> maxOf(1, (days * 1.2).roundToInt())
        Rating.GOOD -> maxOf(3, (days * 2.4).roundToInt())
        Rating.EASY -> maxOf(7, (days * 3.5).roundToInt())
    }.coerceAtMost(365)

    fun rate(rating: Rating, now: Long): Track {
        val next = interval(rating)
        return Track(now + next * DAY, next, now)
    }
}

data class Prompt(val id: String, val english: Boolean)
