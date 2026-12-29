package com.pp.jiocall.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color

/**
 * Motion springs matching MaterialGlass/docs/motion.md:
 * bouncy spatial actors, calm non-bouncy effects.
 */
object GlassMotion {
    fun <T> fastSpatial(): SpringSpec<T> = spring(
        dampingRatio = 0.58f,
        stiffness = 700f,
    )

    fun <T> slowSpatial(): SpringSpec<T> = spring(
        dampingRatio = 0.62f,
        stiffness = 320f,
    )

    fun <T> reactorSpatial(): SpringSpec<T> = spring(
        dampingRatio = 0.45f,
        stiffness = 120f,
    )

    fun <T> fastEffects(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 900f,
    )

    fun <T> defaultEffects(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 420f,
    )
}

/**
 * Expressive Material 3 Tonal Spot seed families matching Rahkeen/MaterialGlass:
 * vibrant, playful, warm — one color family per screen.
 */
enum class GlassSeedPalette(
    val id: String,
    val label: String,
    val seed: Color,
    val secondary: Color,
    val lightBg: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val lightCard: Color,
    val darkBg: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
    val darkCard: Color,
    val glowA: Color,
    val glowB: Color,
) {
    EMERALD(
        id = "emerald",
        label = "Green",
        seed = Color(0xFF2E7D32),
        secondary = Color(0xFF00897B),
        lightBg = Color(0xFFEEF7EE),
        lightContainer = Color(0xFFB7F0B9),
        lightOnContainer = Color(0xFF0A3812),
        lightCard = Color(0xFFFFFFFF),
        darkBg = Color(0xFF0D1F11),
        darkContainer = Color(0xFF1F5428),
        darkOnContainer = Color(0xFFC8F7CC),
        darkCard = Color(0xFF162C1B),
        glowA = Color(0xFF4CAF50),
        glowB = Color(0xFF26A69A),
    ),
    OCEAN(
        id = "ocean",
        label = "Blue",
        seed = Color(0xFF3F6FD8),
        secondary = Color(0xFF0097A7),
        lightBg = Color(0xFFEDF2FC),
        lightContainer = Color(0xFFD2E2FF),
        lightOnContainer = Color(0xFF0C2A62),
        lightCard = Color(0xFFFFFFFF),
        darkBg = Color(0xFF0E162B),
        darkContainer = Color(0xFF224285),
        darkOnContainer = Color(0xFFD8E6FF),
        darkCard = Color(0xFF17233F),
        glowA = Color(0xFF3F6FD8),
        glowB = Color(0xFF4FC3F7),
    ),
    AURORA(
        id = "aurora",
        label = "Purple",
        seed = Color(0xFF7E57C2),
        secondary = Color(0xFFEC407A),
        lightBg = Color(0xFFF3EEFA),
        lightContainer = Color(0xFFE4D6FF),
        lightOnContainer = Color(0xFF2D1260),
        lightCard = Color(0xFFFFFFFF),
        darkBg = Color(0xFF171029),
        darkContainer = Color(0xFF4A2E7E),
        darkOnContainer = Color(0xFFEBDDFF),
        darkCard = Color(0xFF22183A),
        glowA = Color(0xFF7E57C2),
        glowB = Color(0xFFBA68C8),
    ),
    AMBER(
        id = "amber",
        label = "Coral",
        seed = Color(0xFFFF7043),
        secondary = Color(0xFFFFB300),
        lightBg = Color(0xFFFFF1EC),
        lightContainer = Color(0xFFFFD8CB),
        lightOnContainer = Color(0xFF5A1905),
        lightCard = Color(0xFFFFFFFF),
        darkBg = Color(0xFF26120D),
        darkContainer = Color(0xFF7A2B14),
        darkOnContainer = Color(0xFFFFDBD0),
        darkCard = Color(0xFF351B14),
        glowA = Color(0xFFFF7043),
        glowB = Color(0xFFFFB74D),
    ),
    ROSE(
        id = "rose",
        label = "Pink",
        seed = Color(0xFFE91E63),
        secondary = Color(0xFF9C27B0),
        lightBg = Color(0xFFFCEEF3),
        lightContainer = Color(0xFFFFD6E5),
        lightOnContainer = Color(0xFF5B082A),
        lightCard = Color(0xFFFFFFFF),
        darkBg = Color(0xFF240F1A),
        darkContainer = Color(0xFF7B1641),
        darkOnContainer = Color(0xFFFFD9E7),
        darkCard = Color(0xFF321625),
        glowA = Color(0xFFE91E63),
        glowB = Color(0xFFF06292),
    ),
    OBSIDIAN(
        id = "obsidian",
        label = "Teal",
        seed = Color(0xFF009688),
        secondary = Color(0xFF3F6FD8),
        lightBg = Color(0xFFEBF6F4),
        lightContainer = Color(0xFFBCEEE8),
        lightOnContainer = Color(0xFF003731),
        lightCard = Color(0xFFFFFFFF),
        darkBg = Color(0xFF0B1F1D),
        darkContainer = Color(0xFF00574F),
        darkOnContainer = Color(0xFFBDF5EE),
        darkCard = Color(0xFF122C29),
        glowA = Color(0xFF009688),
        glowB = Color(0xFF4DD0E1),
    );

    companion object {
        fun of(id: String?): GlassSeedPalette =
            entries.firstOrNull { it.id == id } ?: EMERALD
    }
}
