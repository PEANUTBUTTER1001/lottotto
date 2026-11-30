package kr.lottotto.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 프로토타입 디자인 토큰(.device[data-theme]) 1:1 이식. */
@Immutable
data class LottoColors(
    val dark: Boolean,
    val bg: Color, val surface: Color, val surface2: Color, val surface3: Color,
    val text: Color, val text2: Color, val text3: Color,
    val line: Color, val lineStrong: Color,
    val primary: Color, val onPrimary: Color, val primarySoft: Color, val onPrimarySoft: Color,
    val danger: Color, val dangerSoft: Color, val success: Color, val successSoft: Color,
    val warning: Color, val warningSoft: Color, val scrim: Color,
)

val LightColors = LottoColors(
    dark = false,
    bg = Color(0xFFF3F4F7), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFE9EBF0), surface3 = Color(0xFFDCDFE6),
    text = Color(0xFF14161B), text2 = Color(0xFF434957), text3 = Color(0xFF5F6574),
    line = Color(0xFFE2E5EB), lineStrong = Color(0xFFBFC4CF),
    primary = Color(0xFF3B37C4), onPrimary = Color(0xFFFFFFFF), primarySoft = Color(0xFFE7E6FA), onPrimarySoft = Color(0xFF2A2699),
    danger = Color(0xFFB3261E), dangerSoft = Color(0xFFFBEAE8), success = Color(0xFF18753A), successSoft = Color(0xFFE2F2E7),
    warning = Color(0xFF7F4E00), warningSoft = Color(0xFFFFF0D2), scrim = Color(0x8C06080E),
)

val DarkColors = LottoColors(
    dark = true,
    bg = Color(0xFF101217), surface = Color(0xFF1A1D24), surface2 = Color(0xFF252932), surface3 = Color(0xFF30343F),
    text = Color(0xFFF2F3F6), text2 = Color(0xFFC7CBD4), text3 = Color(0xFFA0A6B3),
    line = Color(0xFF2B2F38), lineStrong = Color(0xFF474D5A),
    primary = Color(0xFFABA8FF), onPrimary = Color(0xFF16137A), primarySoft = Color(0xFF2C2A72), onPrimarySoft = Color(0xFFE0DEFF),
    danger = Color(0xFFFF9088), dangerSoft = Color(0xFF3B1E1C), success = Color(0xFF7FD79D), successSoft = Color(0xFF15301F),
    warning = Color(0xFFF3C266), warningSoft = Color(0xFF33280F), scrim = Color(0x9E06080E),
)

/** 공 색상: 1~10 노랑, 11~20 파랑, 21~30 빨강, 31~40 회색, 41~45 초록. 숫자는 검은 글씨. */
object BallColors {
    val yellow = Color(0xFFF7C300)
    val blue = Color(0xFF5DB9EC)
    val red = Color(0xFFFF6B6B)
    val gray = Color(0xFFA6AAB2)
    val green = Color(0xFF9DCF33)
    val ink = Color(0xFF111111)
    fun of(n: Int): Color = when {
        n <= 10 -> yellow
        n <= 20 -> blue
        n <= 30 -> red
        n <= 40 -> gray
        else -> green
    }
}

/** 글자 단계 6종(32·24·20·17·16·15, 기본 글씨 기준). */
object LottoType {
    val hero = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 40.sp)
    val h1 = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp)
    val title = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
    val body = TextStyle(fontSize = 17.sp, lineHeight = 24.sp)
    val label = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
    val meta = TextStyle(fontSize = 15.sp, lineHeight = 21.sp)
}

object Dimens {
    val gutter = 16.dp
    val gap = 12.dp
    val gapS = 8.dp
    val touch = 48.dp
    val rSm = 10.dp
    val rMd = 14.dp
    val rLg = 14.dp
}

val LocalLottoColors = staticCompositionLocalOf { LightColors }

/** 현재 테마 색 접근자. */
val lc: LottoColors
    @Composable get() = LocalLottoColors.current

/**
 * @param dark 테마 결과(시스템·라이트·다크 반영 후)
 * @param appFontScale 앱 내 글씨 크기(1·1.15·1.3). Android 글자 크기와 곱해서 적용한다.
 */
@Composable
fun LottottoTheme(dark: Boolean = isSystemInDarkTheme(), appFontScale: Float = 1f, content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(primary = c.primary, onPrimary = c.onPrimary, background = c.bg, surface = c.surface, onSurface = c.text, onBackground = c.text, error = c.danger, surfaceContainerLow = c.surface, surfaceContainer = c.surface, surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface2, inverseSurface = c.text, inverseOnSurface = c.bg, inversePrimary = LightColors.primary)
    } else {
        lightColorScheme(primary = c.primary, onPrimary = c.onPrimary, background = c.bg, surface = c.surface, onSurface = c.text, onBackground = c.text, error = c.danger, surfaceContainerLow = c.surface, surfaceContainer = c.surface, surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface2, inverseSurface = Color(0xFF2A2D35), inverseOnSurface = Color(0xFFF2F3F6), inversePrimary = DarkColors.primary)
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalLottoColors provides c,
        LocalDensity provides Density(density.density, density.fontScale * appFontScale),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
