package kr.lottotto.app.share

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.kakao.sdk.common.util.KakaoCustomTabsClient
import com.kakao.sdk.share.ShareClient
import com.kakao.sdk.share.WebSharerClient
import com.kakao.sdk.template.model.Button
import com.kakao.sdk.template.model.Content
import com.kakao.sdk.template.model.DefaultTemplate
import com.kakao.sdk.template.model.FeedTemplate
import com.kakao.sdk.template.model.Link
import com.kakao.sdk.template.model.TextTemplate
import kr.lottotto.app.domain.Draw
import kr.lottotto.app.ui.format.Fmt
import java.io.File
import java.time.LocalDate

/** 공유 카드. 공개 추첨 정보와 뽑은 번호만 담고 구매 복권 정보는 담지 않는다 (AC-008). */
sealed interface ShareCard {
    /** 내가 뽑은 번호 (1게임 또는 5회 뽑기의 5게임). [round]·[drawDate]는 다음 회차와 추첨일. */
    data class Pick(val games: List<List<Int>>, val round: Int, val drawDate: LocalDate) : ShareCard {
        val numbers: List<Int> get() = games.first()
    }
    data class Result(val draw: Draw) : ShareCard

    val title: String
        get() = when (this) {
            is Pick -> if (games.size > 1) "내가 뽑은 번호 ${games.size}게임" else "내가 뽑은 번호"
            is Result -> "${draw.round}회 당첨번호"
        }
    val subtitle: String
        get() = when (this) {
            is Pick -> "로또 6/45 · ${round}회 ${Fmt.md(drawDate)} 추첨"
            is Result -> "${Fmt.date(draw.drawDate)} 추첨"
        }
}

/**
 * 카카오톡 공유 (D2): 카드 이미지를 만들어 카카오 서버에 올린 뒤 피드 템플릿으로 보낸다.
 * 이미지 업로드가 실패하면 텍스트 템플릿으로 보낸다. 카카오톡이 없으면 웹 공유, 앱 키가 없으면 Android 기본 공유.
 * 설치 링크의 referrer로 공유 경로를 Play Console에서 구분한다 (D3).
 */
class ShareLauncher(private val kakaoEnabled: Boolean) {

    fun share(context: Context, card: ShareCard, onDone: (Boolean) -> Unit) {
        if (!kakaoEnabled) {
            onDone(shareSystem(context, card))
            return
        }
        val file = File(context.cacheDir, "share_card.png")
        try {
            file.outputStream().use { renderCard(card).compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (e: java.io.IOException) {
            sendKakao(context, textTemplate(card), onDone)
            return
        }
        ShareClient.instance.uploadImage(file) { result, error ->
            file.delete()
            val url = result?.infos?.original?.url
            val template = if (error != null || url == null) textTemplate(card) else feedTemplate(card, url)
            sendKakao(context, template, onDone)
        }
    }

    private fun installUrl(card: ShareCard): String = ShareText.installUrl(card)

    private fun feedTemplate(card: ShareCard, imageUrl: String): FeedTemplate {
        val link = Link(webUrl = installUrl(card), mobileWebUrl = installUrl(card))
        return FeedTemplate(
            content = Content(title = "🎱 " + card.title, imageUrl = imageUrl, link = link, description = ShareText.feedDescription(card), imageWidth = CARD_W, imageHeight = CARD_H),
            buttons = listOf(Button("안드로이드 앱 설치", link)),
        )
    }

    private fun textTemplate(card: ShareCard): TextTemplate {
        val link = Link(webUrl = installUrl(card), mobileWebUrl = installUrl(card))
        return TextTemplate(text = ShareText.body(card), link = link, buttonTitle = "안드로이드 앱 설치")
    }

    private fun sendKakao(context: Context, template: DefaultTemplate, onDone: (Boolean) -> Unit) {
        if (ShareClient.instance.isKakaoTalkSharingAvailable(context)) {
            ShareClient.instance.shareDefault(context, template) { result, error ->
                if (error != null || result == null) {
                    onDone(false)
                } else {
                    context.startActivity(result.intent)
                    onDone(true)
                }
            }
        } else {
            val url = WebSharerClient.instance.makeDefaultUrl(template)
            try {
                KakaoCustomTabsClient.openWithDefault(context, url)
                onDone(true)
            } catch (e: UnsupportedOperationException) {
                onDone(shareSystem(context, null, url.toString()))
            } catch (e: ActivityNotFoundException) {
                onDone(shareSystem(context, null, url.toString()))
            }
        }
    }

    private fun shareSystem(context: Context, card: ShareCard?, extra: String? = null): Boolean {
        val text = card?.let { ShareText.withInstallLink(it) } ?: extra.orEmpty()
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return try {
            context.startActivity(Intent.createChooser(send, "보내기").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    /** 카드 이미지 (800×400): 제목·부제·큰 공 6개(+보너스). */
    private fun renderCard(card: ShareCard): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.drawColor(0xFFFFFFFF.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF14161B.toInt(); typeface = Typeface.DEFAULT_BOLD; textSize = 44f }
        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5F6574.toInt(); textSize = 30f }
        cv.drawText(card.title, 48f, 80f, text)
        cv.drawText(card.subtitle, 48f, 128f, sub)
        if (card is ShareCard.Pick && card.games.size > 1) {
            renderGames(cv, card.games, sub)
            return bmp
        }
        val nums = when (card) {
            is ShareCard.Pick -> card.numbers
            is ShareCard.Result -> card.draw.numbers
        }
        val bonus = (card as? ShareCard.Result)?.draw?.bonus
        val r = 44f
        val gap = 14f
        var x = 48f + r
        val y = 240f
        val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt(); typeface = Typeface.DEFAULT_BOLD; textSize = 40f; textAlign = Paint.Align.CENTER }
        fun ball(n: Int): Float {
            val cx = x
            ballPaint.color = argbOf(n)
            cv.drawOval(RectF(cx - r, y - r, cx + r, y + r), ballPaint)
            cv.drawText("$n", cx, y + 14f, numPaint)
            x += r * 2 + gap
            return cx
        }
        nums.forEach { ball(it) }
        if (bonus != null) {
            cv.drawText("+", x - r - 4f, y + 10f, sub)
            x += 20f
            val cx = ball(bonus)
            val cap = Paint(sub).apply { textAlign = Paint.Align.CENTER; textSize = 24f }
            cv.drawText("보너스", cx, y + r + 32f, cap)
        }
        if (card is ShareCard.Result) cv.drawText("출처 동행복권", 48f, CARD_H - 36f, sub)
        return bmp
    }

    /** 5회 뽑기 카드: 제목 아래에 게임마다 한 줄(글자 + 작은 공 6개). */
    private fun renderGames(cv: Canvas, games: List<List<Int>>, sub: Paint) {
        val top = 156f
        val rowH = (CARD_H - top - 20f) / games.size
        val r = minOf(22f, rowH / 2 - 3f)
        val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt(); typeface = Typeface.DEFAULT_BOLD; textSize = r * 0.95f; textAlign = Paint.Align.CENTER }
        val letter = Paint(sub).apply { typeface = Typeface.DEFAULT_BOLD; textSize = r * 1.1f }
        games.forEachIndexed { i, g ->
            val cy = top + rowH * i + rowH / 2
            cv.drawText(Fmt.GAME_LETTERS[i].toString(), 48f, cy + r * 0.4f, letter)
            g.forEachIndexed { j, n ->
                val cx = 110f + r + j * (r * 2 + 12f)
                ballPaint.color = argbOf(n)
                cv.drawOval(RectF(cx - r, cy - r, cx + r, cy + r), ballPaint)
                cv.drawText("$n", cx, cy + r * 0.33f, numPaint)
            }
        }
    }

    private fun argbOf(n: Int): Int = when {
        n <= 10 -> 0xFFF7C300
        n <= 20 -> 0xFF5DB9EC
        n <= 30 -> 0xFFFF6B6B
        n <= 40 -> 0xFFA6AAB2
        else -> 0xFF9DCF33
    }.toInt()

    companion object {
        const val CARD_W = 800
        const val CARD_H = 400
    }
}
