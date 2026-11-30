package kr.lottotto.app.share

import kr.lottotto.app.domain.DrawSchedule
import java.net.URLEncoder
import java.time.LocalDate

/**
 * 카카오톡·기본 공유로 보내는 글 (FR-008). 단톡방에서 앱 없이 바로 읽히도록:
 * - 번호는 공 색과 같은 색 동그라미 + 숫자, 한 줄에 3개씩 두 줄
 * - 회차·추첨일(요일)을 한 줄로, 보너스는 따로 한 줄
 * - 설치 링크는 맨 아래 별도 줄 (짧은 추적값만 붙임, D3)
 * 동그라미 그림이 보이지 않는 오래된 휴대폰에서도 숫자는 그대로 읽힌다.
 */
object ShareText {
    private const val PLAY_URL = "https://play.google.com/store/apps/details?id=kr.lottotto.app"
    private const val GAP = "   "

    /** 공 색상 규칙과 같은 색 동그라미: 1~10 노랑, 11~20 파랑, 21~30 빨강, 31~40 회색, 41~45 초록. */
    fun dot(n: Int): String = when {
        n <= 10 -> "🟡"
        n <= 20 -> "🔵"
        n <= 30 -> "🔴"
        // U+26AA는 기본이 글자 모양이라 이모지 표시 선택자(U+FE0F)를 붙여 다른 동그라미와 같은 폭으로 그리게 한다
        n <= 40 -> "⚪️"
        else -> "🟢"
    }

    /**
     * 숫자 한 칸 폭과 같은 공백(Figure Space). 휴대폰 글꼴의 숫자는 모두 같은 폭이지만 일반 공백은 더 좁아
     * 한 자리 수 칸이 밀린다. 한 자리 수 앞에 이 공백을 넣어 `02`처럼 0을 붙이지 않고 두 자리 칸에 맞춘다.
     */
    const val FIGURE_SPACE = " "

    fun ball(n: Int) = "${dot(n)} ${if (n < 10) FIGURE_SPACE else ""}$n"

    /** 6개를 3개씩 두 줄로. */
    fun numberLines(numbers: List<Int>): String =
        numbers.sorted().chunked(3).joinToString("\n") { row -> row.joinToString(GAP) { ball(it) } }

    /** 5회 뽑기: 게임마다 한 줄 `A  2  9 18 24 35 41` (카카오 텍스트 200자 한도 안에 들도록 동그라미 없이). */
    fun gameLines(games: List<List<Int>>): String =
        games.mapIndexed { i, g ->
            "${"ABCDE"[i]}   " + g.sorted().joinToString("  ") { (if (it < 10) FIGURE_SPACE else "") + it }
        }.joinToString("\n")

    private val WD = arrayOf("월", "화", "수", "목", "금", "토", "일")
    private fun mdw(d: LocalDate) = "${d.monthValue}월 ${d.dayOfMonth}일(${WD[d.dayOfWeek.value - 1]})"

    /** 링크를 뺀 본문. 카카오 텍스트 템플릿(최대 200자)에 그대로 쓴다. */
    fun body(card: ShareCard): String = when (card) {
        is ShareCard.Pick -> buildString {
            appendLine(if (card.games.size > 1) "🎱 내가 뽑은 로또 번호 ${card.games.size}게임" else "🎱 내가 뽑은 로또 번호")
            appendLine("${card.round}회 · ${mdw(card.drawDate)} 추첨")
            appendLine()
            append(if (card.games.size > 1) gameLines(card.games) else numberLines(card.numbers))
        }
        is ShareCard.Result -> buildString {
            val d = card.draw
            appendLine("🎱 로또 ${d.round}회 당첨번호")
            appendLine("${d.drawDate.year}년 ${mdw(d.drawDate)} 추첨")
            appendLine()
            appendLine(numberLines(d.numbers))
            appendLine("➕ 보너스  ${ball(d.bonus)}")
            appendLine()
            append("출처: 동행복권")
        }
    }

    /** 카카오 피드 템플릿 설명 (카드 이미지 아래 한두 줄). */
    fun feedDescription(card: ShareCard): String = when (card) {
        is ShareCard.Pick -> "${card.round}회 · ${mdw(card.drawDate)} 추첨\n" +
            if (card.games.size > 1) "${card.games.size}게임" else card.numbers.sorted().joinToString("  ")
        is ShareCard.Result -> "${mdw(card.draw.drawDate)} 추첨 · 보너스 ${card.draw.bonus} · 출처 동행복권"
    }

    fun installUrl(card: ShareCard): String {
        val content = if (card is ShareCard.Pick) "pick" else "result"
        return "$PLAY_URL&referrer=" + URLEncoder.encode("utm_source=kakao&utm_content=$content", "UTF-8")
    }

    /** 앱 키가 없어 기본 공유로 보낼 때: 본문 + 설치 안내. */
    fun withInstallLink(card: ShareCard): String = buildString {
        appendLine(body(card))
        appendLine()
        appendLine("📲 로또또 안드로이드 앱 설치")
        append(installUrl(card))
    }

    /** 회차 날짜는 일정 규칙으로 계산 (테스트 보조). */
    fun pickFor(numbers: List<Int>, round: Int) = ShareCard.Pick(listOf(numbers), round, DrawSchedule.drawDate(round))

    /** 5회 뽑기 공유 카드 (테스트 보조). */
    fun gamesFor(games: List<List<Int>>, round: Int) = ShareCard.Pick(games, round, DrawSchedule.drawDate(round))
}
