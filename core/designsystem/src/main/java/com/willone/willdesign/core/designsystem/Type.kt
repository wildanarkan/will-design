package com.willone.willdesign.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun montserrat(weight: FontWeight) = Font(
    resId = R.font.montserrat,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Montserrat = FontFamily(
    montserrat(FontWeight.Normal),
    montserrat(FontWeight.Medium),
    montserrat(FontWeight.SemiBold),
    montserrat(FontWeight.Bold),
)

private fun style(weight: FontWeight, size: Int, line: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Montserrat,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

/** Named styles from docs/UI_DESIGN_SPEC.md §2. */
object WdType {
    val Logo = style(FontWeight.Bold, 22, 26, 1.5)
    val LogoSub = style(FontWeight.SemiBold, 10, 14)
    val DisplayTitle = style(FontWeight.SemiBold, 26, 32)
    val TopBarTitle = style(FontWeight.SemiBold, 20, 26)
    val SectionTitle = style(FontWeight.SemiBold, 20, 26)
    val CardTitle = style(FontWeight.Bold, 17, 22)
    val Body = style(FontWeight.Normal, 14, 20)
    val BodyLarge = style(FontWeight.Normal, 16, 23)
    val Label = style(FontWeight.SemiBold, 13, 16)
    val LabelMedium = style(FontWeight.Medium, 13, 16)
    val Caption = style(FontWeight.Medium, 11, 14)
    val CaptionBold = style(FontWeight.SemiBold, 11, 14)
    val SpecValue = style(FontWeight.SemiBold, 15, 20)
}

internal val WdTypography = Typography(
    displaySmall = WdType.DisplayTitle,
    titleLarge = WdType.TopBarTitle,
    titleMedium = WdType.CardTitle,
    bodyLarge = WdType.BodyLarge,
    bodyMedium = WdType.Body,
    labelLarge = WdType.Label,
    labelSmall = WdType.Caption,
)
