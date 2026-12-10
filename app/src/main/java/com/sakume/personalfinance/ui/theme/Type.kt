package com.sakume.personalfinance.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SakuSp {
    val Caption = 12.sp
    val Label = 13.sp
    val Body = 14.sp
    val BodyLarge = 16.sp
    val Title = 18.sp
    val TitleLarge = 20.sp
    val Headline = 22.sp
    val HeadlineLarge = 26.sp
    val DisplayMedium = 28.sp
    val Display = 32.sp
}

private val Base = Typography()

val SakuTypography = Typography(
    displayLarge = Base.displayLarge.copy(fontSize = SakuSp.Display, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    displayMedium = Base.displayMedium.copy(fontSize = SakuSp.DisplayMedium, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    displaySmall = Base.displaySmall.copy(fontSize = SakuSp.HeadlineLarge, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    headlineLarge = Base.headlineLarge.copy(fontSize = SakuSp.HeadlineLarge, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
    headlineMedium = Base.headlineMedium.copy(fontSize = SakuSp.Headline, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    headlineSmall = Base.headlineSmall.copy(fontSize = SakuSp.TitleLarge, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontSize = SakuSp.Title, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
    titleMedium = Base.titleMedium.copy(fontSize = SakuSp.BodyLarge, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.copy(fontSize = SakuSp.Body, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.copy(fontSize = SakuSp.BodyLarge, lineHeight = 22.sp),
    bodyMedium = Base.bodyMedium.copy(fontSize = SakuSp.Body, lineHeight = 20.sp),
    bodySmall = Base.bodySmall.copy(fontSize = SakuSp.Caption, lineHeight = 16.sp),
    labelLarge = Base.labelLarge.copy(fontSize = SakuSp.Body, lineHeight = 20.sp),
    labelMedium = Base.labelMedium.copy(fontSize = SakuSp.Label, lineHeight = 18.sp),
    labelSmall = Base.labelSmall.copy(fontSize = SakuSp.Caption, lineHeight = 16.sp),
)
