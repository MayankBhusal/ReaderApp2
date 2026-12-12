package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ReaderFontOption

val LiterataFontFamily = FontFamily(Font(R.font.literata, FontWeight.Normal))
val LoraFontFamily = FontFamily(Font(R.font.lora, FontWeight.Normal))
val MerriweatherFontFamily = FontFamily(Font(R.font.merriweather, FontWeight.Normal))
val EbGaramondFontFamily = FontFamily(Font(R.font.eb_garamond, FontWeight.Normal))
val PlusJakartaFontFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val InterFontFamily = FontFamily(Font(R.font.inter, FontWeight.Normal))

val NotoArabicFontFamily = FontFamily(Font(R.font.noto_naskh_arabic, FontWeight.Normal))
val NotoDevanagariFontFamily = FontFamily(Font(R.font.noto_serif_devanagari, FontWeight.Normal))
val NotoHebrewFontFamily = FontFamily(Font(R.font.noto_serif_hebrew, FontWeight.Normal))
val NotoThaiFontFamily = FontFamily(Font(R.font.noto_serif_thai, FontWeight.Normal))
val NotoJpFontFamily = FontFamily(Font(R.font.noto_sans_jp, FontWeight.Normal))
val NotoKrFontFamily = FontFamily(Font(R.font.noto_sans_kr, FontWeight.Normal))
val NotoScFontFamily = FontFamily(Font(R.font.noto_sans_sc, FontWeight.Normal))

fun resolveReadingFontFamily(
    option: ReaderFontOption,
    languageCode: String
): FontFamily {
    val cleanLang = languageCode.lowercase().trim().substringBefore("-").substringBefore("_")
    return when (option) {
        ReaderFontOption.AUTO -> when (cleanLang) {
            "ar", "fa", "ur", "ps", "ku", "sd", "ug" -> NotoArabicFontFamily
            "hi", "mr", "ne", "sa", "bh", "mai" -> NotoDevanagariFontFamily
            "he", "iw", "yi" -> NotoHebrewFontFamily
            "th", "lo" -> NotoThaiFontFamily
            "ja" -> NotoJpFontFamily
            "ko" -> NotoKrFontFamily
            "zh", "yue", "wuu" -> NotoScFontFamily
            else -> LiterataFontFamily
        }
        ReaderFontOption.LITERATA -> LiterataFontFamily
        ReaderFontOption.LORA -> LoraFontFamily
        ReaderFontOption.MERRIWEATHER -> MerriweatherFontFamily
        ReaderFontOption.EB_GARAMOND -> EbGaramondFontFamily
        ReaderFontOption.PLUS_JAKARTA_SANS -> PlusJakartaFontFamily
        ReaderFontOption.INTER -> InterFontFamily
        ReaderFontOption.NOTO_NASKH_ARABIC -> NotoArabicFontFamily
        ReaderFontOption.NOTO_SERIF_DEVANAGARI -> NotoDevanagariFontFamily
        ReaderFontOption.NOTO_SERIF_HEBREW -> NotoHebrewFontFamily
        ReaderFontOption.NOTO_SERIF_THAI -> NotoThaiFontFamily
        ReaderFontOption.NOTO_SANS_JP -> NotoJpFontFamily
        ReaderFontOption.NOTO_SANS_KR -> NotoKrFontFamily
        ReaderFontOption.NOTO_SANS_SC -> NotoScFontFamily
    }
}

val LexiTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = LiterataFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = LiterataFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 34.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = LiterataFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)
