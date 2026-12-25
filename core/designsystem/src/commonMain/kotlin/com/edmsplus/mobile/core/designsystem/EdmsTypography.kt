package com.edmsplus.mobile.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.inter_variable
import com.edmsplus.mobile.core.designsystem.resources.outfit_variable
import org.jetbrains.compose.resources.Font

/** The scale from the foundation spec: display 28, title 22, heading 18, subheading 16, body 15, small 13, label 12, overline 11. */
@Immutable
class EdmsTypography(
    val display: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val subheading: TextStyle,
    val body: TextStyle,
    val bodyStrong: TextStyle,
    val bodySmall: TextStyle,
    val label: TextStyle,
    val button: TextStyle,
    /** 11 sp with 0.8 tracking. Callers upper-case the text (see `SectionHeader`). */
    val overline: TextStyle,
    /** Big digits for one-time codes and number matching. */
    val numeral: TextStyle,
    val mono: TextStyle,
)

@Composable
private fun interFamily(): FontFamily {
    val regular = Font(Res.font.inter_variable, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400)))
    val medium = Font(Res.font.inter_variable, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500)))
    val semiBold = Font(Res.font.inter_variable, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600)))
    return remember(regular, medium, semiBold) { FontFamily(regular, medium, semiBold) }
}

@Composable
private fun outfitFamily(): FontFamily {
    val semiBold = Font(Res.font.outfit_variable, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600)))
    val bold = Font(Res.font.outfit_variable, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700)))
    return remember(semiBold, bold) { FontFamily(semiBold, bold) }
}

/** Outfit family, for the wordmark and anything else that needs it directly. */
@Composable
internal fun rememberOutfit(): FontFamily = outfitFamily()

@Composable
internal fun rememberEdmsTypography(): EdmsTypography {
    val inter = interFamily()
    val outfit = outfitFamily()
    return remember(inter, outfit) {
        EdmsTypography(
            display = TextStyle(fontFamily = outfit, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
            title = TextStyle(fontFamily = outfit, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
            heading = TextStyle(fontFamily = outfit, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
            subheading = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
            body = TextStyle(fontFamily = inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
            bodyStrong = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp),
            bodySmall = TextStyle(fontFamily = inter, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
            label = TextStyle(fontFamily = inter, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
            button = TextStyle(fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
            overline = TextStyle(
                fontFamily = inter, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.8.sp,
            ),
            numeral = TextStyle(
                fontFamily = outfit, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 52.sp, letterSpacing = 2.sp,
            ),
            mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp),
        )
    }
}
