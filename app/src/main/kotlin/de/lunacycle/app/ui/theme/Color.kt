package de.lunacycle.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Material 3 Light Palette (Warm Berry / Rose + Sage Teal)
val BerryPrimaryLight = Color(0xFF9E3B5A)
val OnBerryPrimaryLight = Color(0xFFFFFFFF)
val BerryPrimaryContainerLight = Color(0xFFFFD9E2)
val OnBerryPrimaryContainerLight = Color(0xFF3E001A)

val SageSecondaryLight = Color(0xFF3A6B62)
val OnSageSecondaryLight = Color(0xFFFFFFFF)
val SageSecondaryContainerLight = Color(0xFFBCECE2)
val OnSageSecondaryContainerLight = Color(0xFF00201B)

val PlumTertiaryLight = Color(0xFF7D5260)
val OnPlumTertiaryLight = Color(0xFFFFFFFF)
val PlumTertiaryContainerLight = Color(0xFFFFD8E4)
val OnPlumTertiaryContainerLight = Color(0xFF31111D)

val BackgroundLight = Color(0xFFFFF8F8)
val OnBackgroundLight = Color(0xFF22191C)
val SurfaceLight = Color(0xFFFFF8F8)
val OnSurfaceLight = Color(0xFF22191C)
val SurfaceVariantLight = Color(0xFFF3DDE1)
val OnSurfaceVariantLight = Color(0xFF514347)
val OutlineLight = Color(0xFF847377)

// Material 3 Dark Palette
val BerryPrimaryDark = Color(0xFFFFB1C4)
val OnBerryPrimaryDark = Color(0xFF610C2D)
val BerryPrimaryContainerDark = Color(0xFF7F2343)
val OnBerryPrimaryContainerDark = Color(0xFFFFD9E2)

val SageSecondaryDark = Color(0xFFA0D0C6)
val OnSageSecondaryDark = Color(0xFF033730)
val SageSecondaryContainerDark = Color(0xFF21524A)
val OnSageSecondaryContainerDark = Color(0xFFBCECE2)

val PlumTertiaryDark = Color(0xFFEFB8C8)
val OnPlumTertiaryDark = Color(0xFF492532)
val PlumTertiaryContainerDark = Color(0xFF633B48)
val OnPlumTertiaryContainerDark = Color(0xFFFFD8E4)

val BackgroundDark = Color(0xFF1A1114)
val OnBackgroundDark = Color(0xFFF0DEE2)
val SurfaceDark = Color(0xFF1A1114)
val OnSurfaceDark = Color(0xFFF0DEE2)
val SurfaceVariantDark = Color(0xFF514347)
val OnSurfaceVariantDark = Color(0xFFD6C2C6)
val OutlineDark = Color(0xFF9E8C90)

@Immutable
data class LunaCyclePalette(
    val period: Color,
    val onPeriod: Color,
    val predictedPeriod: Color,
    val fertile: Color,
    val onFertile: Color,
    val ovulation: Color,
    val onOvulation: Color,
    val spotting: Color,
)

val LightLunaCyclePalette = LunaCyclePalette(
    period = Color(0xFFC23B5A),
    onPeriod = Color(0xFFFFFFFF),
    predictedPeriod = Color(0xFFF6B7C6),
    fertile = Color(0xFF3A7D6B),
    onFertile = Color(0xFFFFFFFF),
    ovulation = Color(0xFF1E5E52),
    onOvulation = Color(0xFFFFFFFF),
    spotting = Color(0xFFD98296),
)

val DarkLunaCyclePalette = LunaCyclePalette(
    period = Color(0xFFFF8CA6),
    onPeriod = Color(0xFF530820),
    predictedPeriod = Color(0xFF7C3246),
    fertile = Color(0xFF82C7B7),
    onFertile = Color(0xFF00372E),
    ovulation = Color(0xFFA8E5D7),
    onOvulation = Color(0xFF00201A),
    spotting = Color(0xFFC9788B),
)
