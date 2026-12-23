package kr.lottotto.app.ui.kit

import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kr.lottotto.app.ui.theme.BallColors
import kr.lottotto.app.ui.theme.lc

/** 기기 `애니메이션 줄이기` 설정 (NFR-A11Y-001). true면 공 등장·스캔선 애니메이션 제거. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** 공 크기 5단계 (뽑기 결과 XL ~ 출현 횟수 목록 XS). 글씨 크기에 맞춰 함께 커진다. */
enum class BallSize(val diameter: Int, val font: Int, val gap: Int) {
    XL(108, 48, 16), LG(52, 24, 8), MD(40, 19, 5), SM(34, 17, 4), XS(30, 15, 4)
}

/** 공은 글씨 크기를 따라 커지되 최대 1.5배까지만 (시스템 200%에서 한 줄에 공 1개가 되는 문제 방지). */
private const val MAX_BALL_SCALE = 1.5f

@Composable
fun ballScale(): Float = minOf(LocalDensity.current.fontScale, MAX_BALL_SCALE)

/** 이 지름(dp)보다 작은 공은 그림자 없이 음영만 넣는다 (작은 공이 번져 보이지 않게). */
private const val SHADOW_FROM = 38f

/** 공 입체감 (R23): 왼쪽 위 빛 + 오른쪽 아래 옅은 음영 + 오른쪽 아래 그림자. 숫자 대비를 위해 음영은 20%까지만. */
private fun Modifier.ball3d(color: Color, dark: Boolean, shadow: Boolean): Modifier = drawWithCache {
    val d = size.minDimension
    val r = d / 2
    val hi = Brush.radialGradient(
        0f to Color.White.copy(alpha = if (dark) BallShade.HI_ALPHA_DARK else BallShade.HI_ALPHA), BallShade.HI_END to Color.White.copy(alpha = 0f),
        center = Offset(d * BallShade.HI_X, d * BallShade.HI_Y), radius = d * BallShade.HI_R,
    )
    val lo = Brush.radialGradient(
        BallShade.LO_START to Color.Transparent, 1f to Color.Black.copy(alpha = BallShade.LO_ALPHA),
        center = Offset(d * BallShade.LO_X, d * BallShade.LO_Y), radius = d * BallShade.LO_R,
    )
    // 빛이 왼쪽 위에서 오므로 그림자는 오른쪽 아래로만 나온다
    val drop = 2.5.dp.toPx()
    val blur = 2.5.dp.toPx()
    val shadowAt = Offset(r + drop, r + drop)
    val sc = if (dark) Color.Black.copy(alpha = 0.6f) else Color(0xFF141828).copy(alpha = 0.28f)
    val sr = r + 1.dp.toPx()
    val shadowBrush = Brush.radialGradient((r - blur) / sr to sc, 1f to sc.copy(alpha = 0f), center = shadowAt, radius = sr)
    onDrawBehind {
        if (shadow) drawCircle(shadowBrush, sr, shadowAt)
        drawCircle(color, r)
        drawCircle(lo, r)
        drawCircle(hi, r)
    }
}

/** [diameter]를 주면 그 크기로 그리고 글자도 같은 비율로 줄인다 (한 줄 맞춤용). */
@Composable
fun Ball(n: Int, size: BallSize, ghost: Boolean = false, modifier: Modifier = Modifier, diameter: Float? = null) {
    val fs = LocalDensity.current.fontScale
    val dv = diameter ?: (size.diameter * ballScale())
    val scale = dv / size.diameter
    val d = dv.dp
    val base = modifier.size(d)
    val m = if (ghost) base.border(2.dp, lc.lineStrong, CircleShape) else base.ball3d(BallColors.of(n), lc.dark, shadow = dv >= SHADOW_FROM)
    Box(m, contentAlignment = Alignment.Center) {
        Text(
            "$n",
            style = TextStyle(fontSize = (size.font * scale / fs).sp, fontWeight = if (ghost) FontWeight.SemiBold else FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
            color = if (ghost) lc.text3 else BallColors.ink,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 번호 줄. [hits]가 있으면 맞은 숫자만 채우고 나머지는 외곽선.
 * 화면 읽기에는 번호·보너스·맞은 숫자를 한 문장으로 제공한다.
 * [animKey]가 바뀌면 공이 순서대로 등장한다(애니메이션 줄이기 시 생략).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BallRow(
    numbers: List<Int>,
    size: BallSize,
    modifier: Modifier = Modifier,
    bonus: Int? = null,
    hits: Set<Int>? = null,
    label: String = "",
    showBonusCap: Boolean = true,
    /** 보너스 공과 `보너스` 글자 사이 여백(dp). */
    bonusCapGap: Int = 0,
    animKey: Int? = null,
    center: Boolean = false,
    /** true면 줄 폭을 끝까지 채우도록 공을 키운다 (최대 [FILL_MAX_BALL]dp). 양 끝이 위아래 글자와 같은 여백에 맞춰진다. */
    fill: Boolean = false,
) {
    val desc = buildString {
        append(label)
        append(numbers.joinToString(", "))
        if (bonus != null) append(", 보너스 $bonus")
        if (hits != null) append(", 맞은 숫자 ${if (hits.isEmpty()) "없음" else hits.sorted().joinToString(", ")}")
    }
    val arrange = Arrangement.spacedBy(size.gap.dp, if (center) Alignment.CenterHorizontally else Alignment.Start)
    BoxWithConstraints(modifier.clearAndSetSemantics { contentDescription = desc }) {
        // 본번호와 보너스를 한 줄에 두도록 공 지름을 폭에 맞춰 줄인다 (최대는 원래 크기).
        // 너무 작아져야 하면(MIN_FIT_BALL 미만) 기존처럼 줄바꿈한다. XL(뽑기 결과 3+3 배치)은 제외.
        val want = if (fill) maxOf(size.diameter.toFloat(), FILL_MAX_BALL) * ballScale() else size.diameter * ballScale()
        val count = numbers.size + if (bonus != null) 1 else 0
        val extra = (count - 1) * size.gap + if (bonus != null) PLUS_W + size.gap else 0
        val d = if (constraints.hasBoundedWidth) minOf(want, (maxWidth.value - extra) / count) else want
        // 줄바꿈 배치용 지름. XL(뽑기 결과)은 큰 글씨에서도 한 줄 3개가 들어가도록 폭에 맞춰 줄인다
        val flowD = if (size == BallSize.XL && constraints.hasBoundedWidth) minOf(want, (maxWidth.value - 2 * size.gap) / 3) else want
        if (size != BallSize.XL && d >= MIN_FIT_BALL) {
            Row(if (center) Modifier.fillMaxWidth() else Modifier, horizontalArrangement = arrange, verticalAlignment = Alignment.Top) {
                numbers.forEachIndexed { i, n ->
                    PopIn(animKey, i) { Ball(n, size, ghost = hits != null && n !in hits, diameter = d) }
                }
                if (bonus != null) {
                    Box(Modifier.width(PLUS_W.dp).height(d.dp), contentAlignment = Alignment.Center) {
                        Text("+", color = lc.text3, fontWeight = FontWeight.Bold)
                    }
                    BonusBall(bonus, size, showBonusCap, bonusCapGap, d)
                }
            }
        } else {
            FlowRow(
                // 가운데 정렬은 줄 폭을 채워야 적용된다 (뽑기 결과 XL 3+3 배치)
                modifier = if (center) Modifier.fillMaxWidth() else Modifier,
                horizontalArrangement = arrange,
                verticalArrangement = Arrangement.spacedBy(size.gap.dp),
                maxItemsInEachRow = if (size == BallSize.XL) 3 else Int.MAX_VALUE,
            ) {
                numbers.forEachIndexed { i, n ->
                    PopIn(animKey, i) { Ball(n, size, ghost = hits != null && n !in hits, diameter = flowD) }
                }
                if (bonus != null) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(want.dp), contentAlignment = Alignment.Center) {
                            Text("+", color = lc.text3, fontWeight = FontWeight.Bold)
                        }
                        BonusBall(bonus, size, showBonusCap, bonusCapGap, want)
                    }
                }
            }
        }
    }
}

/** 한 줄 맞춤에서 `+` 칸 폭(dp)과 공 최소 지름(dp). */
private const val PLUS_W = 14
private const val MIN_FIT_BALL = 28f
/** 폭 채우기(fill) 공의 최대 지름(dp). 휴대폰 폭에서는 이보다 작게 맞춰져 줄이 양 끝까지 찬다. */
private const val FILL_MAX_BALL = 64f

/** 보너스 공 + `보너스` 글자. 글자 폭은 공 지름에 맞춰 크기를 정한다 (공보다 넓어져 잘리거나 줄이 밀리지 않게). */
@Composable
private fun BonusBall(bonus: Int, size: BallSize, showCap: Boolean, capGap: Int, d: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Ball(bonus, size, diameter = d)
        if (showCap) {
            val base = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val style = remember(d, density) {
                val w = measurer.measure("보너스", base).size.width.toFloat()
                val target = with(density) { d.dp.toPx() } * 0.98f // 반올림으로 끝 글자가 잘리지 않게 약간 여유
                // 큰 글씨 배율은 글자 크기마다 달라 픽셀로 계산한 뒤 되돌린다
                base.copy(fontSize = with(density) { (base.fontSize.toPx() * target / w).toSp() })
            }
            Text("보너스", Modifier.padding(top = capGap.dp).width(d.dp), style = style, color = lc.text3, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PopIn(animKey: Int?, index: Int, content: @Composable () -> Unit) {
    if (animKey == null || LocalReduceMotion.current) {
        content()
        return
    }
    val s = remember(animKey) { Animatable(0.4f) }
    val a = remember(animKey) { Animatable(0f) }
    LaunchedEffect(animKey) {
        delay(index * 60L)
        a.animateTo(1f, tween(200))
    }
    LaunchedEffect(animKey) {
        delay(index * 60L)
        s.animateTo(1f, tween(380, easing = CubicBezierEasing(.2f, .8f, .3f, 1.2f)))
    }
    Box(Modifier.scale(s.value).alpha(a.value)) { content() }
}
