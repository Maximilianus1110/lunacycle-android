package de.lunacycle.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Botanical & Earthy Spa Journal Palette (Warm Linen, Cream, Terracotta Clay & Herbal Sage)
val TerracottaPrimaryLight = Color(0xFFB55D4C)
val OnTerracottaPrimaryLight = Color(0xFFFFFBF8)
val TerracottaContainerLight = Color(0xFFF7DFD8)
val OnTerracottaContainerLight = Color(0xFF42170E)

val SageSecondaryLight = Color(0xFF567362)
val OnSageSecondaryLight = Color(0xFFFAFDF9)
val SageSecondaryContainerLight = Color(0xFFDCE8DF)
val OnSageSecondaryContainerLight = Color(0xFF172B20)

val SandTertiaryLight = Color(0xFF8C6E4D)
val OnSandTertiaryLight = Color(0xFFFFFBF7)
val SandTertiaryContainerLight = Color(0xFFF3E4D2)
val OnSandTertiaryContainerLight = Color(0xFF33210D)

val BackgroundLinenLight = Color(0xFFFAF6F0)
val OnBackgroundCocoaLight = Color(0xFF2B231E)
val SurfaceCreamLight = Color(0xFFFFFCF8)
val OnSurfaceCocoaLight = Color(0xFF2B231E)
val SurfaceVariantPebbleLight = Color(0xFFF0E8DE)
val OnSurfaceVariantClayLight = Color(0xFF61544B)
val OutlineStoneLight = Color(0xFF938377)
val OutlineVariantLinenLight = Color(0xFFE3D7C9)

// Botanical Evening Dark Palette (Warm Espresso, Muted Terracotta & Soft Moss)
val TerracottaPrimaryDark = Color(0xFFEBA899)
val OnTerracottaPrimaryDark = Color(0xFF522016)
val TerracottaContainerDark = Color(0xFF703428)
val OnTerracottaContainerDark = Color(0xFFFBE1DA)

val SageSecondaryDark = Color(0xFFA8C6B3)
val OnSageSecondaryDark = Color(0xFF1B3627)
val SageSecondaryContainerDark = Color(0xFF324E3E)
val OnSageSecondaryContainerDark = Color(0xFFDCE8DF)

val SandTertiaryDark = Color(0xFFDEC1A0)
val OnSandTertiaryDark = Color(0xFF3E2B15)
val SandTertiaryContainerDark = Color(0xFF594127)
val OnSandTertiaryContainerDark = Color(0xFFF3E4D2)

val BackgroundEspressoDark = Color(0xFF1B1613)
val OnBackgroundCreamDark = Color(0xFFEDE3DA)
val SurfaceEspressoDark = Color(0xFF241E1A)
val OnSurfaceCreamDark = Color(0xFFEDE3DA)
val SurfaceVariantBarkDark = Color(0xFF382F29)
val OnSurfaceVariantSandDark = Color(0xFFD2C3B7)
val OutlineBarkDark = Color(0xFF99897D)
val OutlineVariantBarkDark = Color(0xFF4B4039)

@Immutable
data class LunaCyclePalette(
    val period: Color,
    val onPeriod: Color,
    val periodSoft: Color,
    val predictedPeriod: Color,
    val fertile: Color,
    val onFertile: Color,
    val fertileSoft: Color,
    val ovulation: Color,
    val onOvulation: Color,
    val ovulationSoft: Color,
    val lutealWarm: Color,
    val lutealSoft: Color,
    val spotting: Color,
    val paperCard: Color,
    val paperBorder: Color,
    val botanicalLeaf: Color,
    val botanicalPetal: Color,
    val botanicalGold: Color,
)

val LightLunaCyclePalette = LunaCyclePalette(
    period = Color(0xFFB85B4C),
    onPeriod = Color(0xFFFFFBF8),
    periodSoft = Color(0xFFF8E3DC),
    predictedPeriod = Color(0xFFECC6BB),
    fertile = Color(0xFF5B7D69),
    onFertile = Color(0xFFFAFDF9),
    fertileSoft = Color(0xFFDFECE3),
    ovulation = Color(0xFF3F6A58),
    onOvulation = Color(0xFFFAFDF9),
    ovulationSoft = Color(0xFFD3E6DC),
    lutealWarm = Color(0xFF9B7650),
    lutealSoft = Color(0xFFF3E6D5),
    spotting = Color(0xFFD49284),
    paperCard = Color(0xFFFFFCF7),
    paperBorder = Color(0xFFE6DBD0),
    botanicalLeaf = Color(0xFF6B8E78),
    botanicalPetal = Color(0xFFD98B7C),
    botanicalGold = Color(0xFFC89D66),
)

val DarkLunaCyclePalette = LunaCyclePalette(
    period = Color(0xFFE89B8C),
    onPeriod = Color(0xFF4B190F),
    periodSoft = Color(0xFF4E2921),
    predictedPeriod = Color(0xFF6B3A30),
    fertile = Color(0xFF9BC2AB),
    onFertile = Color(0xFF143121),
    fertileSoft = Color(0xFF283F32),
    ovulation = Color(0xFFB5DEC6),
    onOvulation = Color(0xFF0E291B),
    ovulationSoft = Color(0xFF2E4B3B),
    lutealWarm = Color(0xFFD8B48E),
    lutealSoft = Color(0xFF433322),
    spotting = Color(0xFFC9897C),
    paperCard = Color(0xFF26201C),
    paperBorder = Color(0xFF433831),
    botanicalLeaf = Color(0xFF8BB399),
    botanicalPetal = Color(0xFFE29D8F),
    botanicalGold = Color(0xFFD8B27C),
)
