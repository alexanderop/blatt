package io.github.alexanderop.blatt.feature.dictionary

import kotlinx.serialization.Serializable

@Serializable
data class Sense(
    val german: String,
    val definition: String,
    val example: String = "",
    val part: String = "",
    val ipa: String = ""
)
