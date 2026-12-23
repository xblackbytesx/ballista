package com.xblackbytesx.ballista.settings

import kotlinx.serialization.Serializable

/**
 * A theme as a shareable file (decision 8): `{"ballistaTheme": 1, "name": ..., "look": {...}}`.
 * The version lets a later format refuse cleanly instead of half-loading.
 */
object ThemeCodec {
    const val VERSION = 1
    const val MIME = "application/json"

    @Serializable
    private data class ThemeFile(
        val ballistaTheme: Int,
        val name: String,
        val look: Look,
    )

    fun encode(theme: Theme): String =
        BallistaJson.encodeToString(ThemeFile.serializer(), ThemeFile(VERSION, theme.name, theme.look))

    /** The theme in [text], with a fresh id, or an [ImportException] saying why not. */
    fun decode(text: String, newId: () -> String): Result<Theme> = try {
        val file = BallistaJson.decodeFromString(ThemeFile.serializer(), text)
        when {
            file.ballistaTheme > VERSION -> Result.failure(ImportException(ImportProblem.NEWER))
            file.name.isBlank() -> Result.failure(ImportException(ImportProblem.UNREADABLE))
            else -> Result.success(Theme(id = newId(), name = file.name.trim().take(40), look = file.look.sanitized()))
        }
    } catch (_: IllegalArgumentException) {
        // SerializationException is one too.
        Result.failure(ImportException(ImportProblem.UNREADABLE))
    }

    fun fileName(theme: Theme): String =
        theme.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "theme" } + ".ballista-theme.json"
}

/** Clamps every number to the range the settings screens offer. */
fun Look.sanitized(): Look = withLegacyBlackSplit().copy(
    clockWeight = clockWeight.coerceIn(100, 900),
    clockScale = clockScale.coerceIn(0.5f, 2f),
    labelSize = labelSize.coerceIn(12f, 40f),
    labelWeight = labelWeight.coerceIn(100, 900),
    rowSpacing = rowSpacing.coerceIn(0f, 24f),
    iconSize = iconSize.coerceIn(16f, 64f),
    waveIdleAlpha = waveIdleAlpha.coerceIn(0f, 1f),
    wavePosition = wavePosition.coerceIn(0f, 1f),
    homeDim = homeDim.coerceIn(0f, 0.9f),
    listDim = listDim.coerceIn(0f, 1f),
)
