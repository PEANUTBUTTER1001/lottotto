package kr.lottotto.app.ui.kit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import kr.lottotto.app.ui.theme.BallColors

/** 공 입체감 값 (R23). 화면·위젯·공유 이미지가 같은 값을 쓴다. 음영은 글자 대비 4.5:1을 지키는 20%까지. */
object BallShade {
    const val HI_X = 0.32f
    const val HI_Y = 0.24f
    const val HI_END = 0.46f
    const val HI_ALPHA = 0.55f
    const val HI_ALPHA_DARK = 0.42f
    const val LO_X = 0.42f
    const val LO_Y = 0.36f
    const val LO_START = 0.48f
    const val LO_ALPHA = 0.20f

    /** 그러데이션 반지름: 중심에서 가장 먼 모서리까지 (지름 대비, CSS farthest-corner와 같음). */
    val HI_R = kotlin.math.hypot(1f - HI_X, 1f - HI_Y)
    val LO_R = kotlin.math.hypot(1f - LO_X, 1f - LO_Y)
}

/** Compose를 쓸 수 없는 곳(위젯·공유 이미지)의 공 그리기. */
object BallPainter {
    private const val GAP = 5f
    private const val PLUS = 14f
    private const val SHADOW_R = 1.05f

    /** 마지막 공의 그림자가 오른쪽 끝에서 잘리지 않게 두는 여유 (지름 대비). */
    private const val EDGE = 0.06f

    /** 중심 ([cx], [cy]), 반지름 [r]인 공과 숫자를 그린다. */
    fun draw(cv: Canvas, n: Int, cx: Float, cy: Float, r: Float, textSize: Float) {
        val d = r * 2
        val left = cx - r
        val top = cy - r
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // 오른쪽 아래 그림자
        val s = r * 0.11f
        p.shader = RadialGradient(cx + s, cy + s, r * SHADOW_R, intArrayOf(0x47141828, 0x47141828, 0x00141828), floatArrayOf(0f, 0.82f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx + s, cy + s, r * SHADOW_R, p)
        p.shader = null
        p.color = BallColors.of(n).toArgb()
        cv.drawCircle(cx, cy, r, p)
        val lo = (BallShade.LO_ALPHA * 255).toInt() shl 24
        p.shader = RadialGradient(left + d * BallShade.LO_X, top + d * BallShade.LO_Y, d * BallShade.LO_R, intArrayOf(0, 0, lo), floatArrayOf(0f, BallShade.LO_START, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r, p)
        val hi = ((BallShade.HI_ALPHA * 255).toInt() shl 24) or 0xFFFFFF
        p.shader = RadialGradient(left + d * BallShade.HI_X, top + d * BallShade.HI_Y, d * BallShade.HI_R, intArrayOf(hi, 0x00FFFFFF), floatArrayOf(0f, BallShade.HI_END), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r, p)
        val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BallColors.ink.toArgb()
            typeface = Typeface.DEFAULT_BOLD
            this.textSize = textSize
            textAlign = Paint.Align.CENTER
        }
        cv.drawText("$n", cx, cy - (t.ascent() + t.descent()) / 2, t)
    }

    private fun diameter(width: Float, count: Int, bonus: Boolean): Float {
        val balls = count + if (bonus) 1 else 0
        val extra = (balls - 1) * GAP + if (bonus) PLUS + GAP else 0f
        return minOf((width - extra) / (balls + EDGE), 52f)
    }

    /** 번호 줄 높이(dp). 아래 그림자 여유를 포함한다. */
    fun rowHeight(width: Float, count: Int, bonus: Boolean): Float = diameter(width, count, bonus) * 1.12f

    /** 폭 [width]dp에 맞춘 번호 줄 그림 (위젯용). */
    fun row(numbers: List<Int>, bonus: Int?, width: Float, density: Float): Bitmap {
        val d = diameter(width, numbers.size, bonus != null)
        val bmp = Bitmap.createBitmap((width * density).toInt(), (d * 1.12f * density).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(density, density)
        val r = d / 2
        var x = r
        numbers.forEach { n ->
            draw(cv, n, x, r, r * 0.96f, d * 0.46f)
            x += d + GAP
        }
        if (bonus != null) {
            val plus = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8A90A0.toInt(); typeface = Typeface.DEFAULT_BOLD; textSize = 18f; textAlign = Paint.Align.CENTER }
            cv.drawText("+", x - r + PLUS / 2, r - (plus.ascent() + plus.descent()) / 2, plus)
            draw(cv, bonus, x + PLUS + GAP, r, r * 0.96f, d * 0.46f)
        }
        return bmp
    }
}
