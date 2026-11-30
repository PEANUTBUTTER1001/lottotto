package kr.lottotto.app.ui.format

import kr.lottotto.app.domain.BlockCause
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.Judgement
import kr.lottotto.app.domain.PickCondition
import kr.lottotto.app.domain.PickFix
import kr.lottotto.app.domain.PickMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

/** 프로토타입 표시 규칙(fmt*·criteriaText·rankText) 1:1 이식. 모든 날짜는 Asia/Seoul. */
object Fmt {
    private val WD = arrayOf("월", "화", "수", "목", "금", "토", "일")

    private fun wd(d: LocalDate) = WD[d.dayOfWeek.value - 1]
    private fun z(i: Instant): ZonedDateTime = i.atZone(DrawSchedule.ZONE)

    /** 2026년 11월 21일 (토) */
    fun date(d: LocalDate) = "${d.year}년 ${d.monthValue}월 ${d.dayOfMonth}일 (${wd(d)})"

    /** 11월 21일 */
    fun md(d: LocalDate) = "${d.monthValue}월 ${d.dayOfMonth}일"

    /** 11월 28일 토요일 */
    fun mdw(d: LocalDate) = "${md(d)} ${wd(d)}요일"

    /** 오후 8:35 */
    fun time(i: Instant): String {
        val t = z(i)
        val h = t.hour
        return "${if (h < 12) "오전" else "오후"} ${if (h % 12 == 0) 12 else h % 12}:${t.minute.toString().padStart(2, '0')}"
    }

    /** 11월 21일 오후 8:35 */
    fun mdt(i: Instant) = "${md(z(i).toLocalDate())} ${time(i)}"

    /** 2026년 11월 21일 오후 8:35 */
    fun full(i: Instant): String = "${z(i).year}년 ${mdt(i)}"

    fun roundDate(round: Int) = DrawSchedule.drawDate(round)

    /** 1,759,099,758 (세 자리 쉼표). */
    fun num(v: Long): String = "%,d".format(java.util.Locale.US, v)

    /** 1,759,099,758원 */
    fun won(v: Long) = "${num(v)}원"

    fun modeName(m: PickMode) = when (m) {
        PickMode.RANDOM -> "전체 숫자"
        PickMode.HOT -> "많이 나온 숫자"
        PickMode.COLD -> "적게 나온 숫자"
    }

    /** 결과 화면 상단 적용 기준 문구. */
    fun criteria(c: PickCondition, candCount: Int?): String {
        val p = mutableListOf(
            if (c.mode == PickMode.RANDOM) "1~45 전체에서 뽑음"
            else "최근 50회 · ${if (c.mode == PickMode.HOT) "많이" else "적게"} 나온 숫자${candCount?.let { " ${it}개" } ?: ""}에서 뽑음",
        )
        if (c.include.isNotEmpty()) p += "꼭 넣은 숫자 ${c.include.joinToString(", ")}"
        if (c.exclude.isNotEmpty()) p += "뺀 숫자 ${c.exclude.joinToString(", ")}"
        if (c.oddEven) p += "홀짝 3개씩"
        return p.joinToString(" · ")
    }

    /** 뽑기 결과 화면용: 기본(1~45 전체·조건 없음)이면 null, 그 밖에는 적용한 조건만. */
    fun criteriaExtra(c: PickCondition, candCount: Int?): String? {
        val full = criteria(c, candCount)
        if (c.mode != PickMode.RANDOM) return full
        return full.removePrefix("1~45 전체에서 뽑음").removePrefix(" · ").ifEmpty { null }
    }

    /** 저장 목록 한 줄 요약. */
    fun criteriaShort(c: PickCondition): String {
        val p = mutableListOf(if (c.mode == PickMode.RANDOM) "무작위" else modeName(c.mode))
        if (c.include.isNotEmpty()) p += "넣기 ${c.include.joinToString(", ")}"
        if (c.exclude.isNotEmpty()) p += "빼기 ${c.exclude.joinToString(", ")}"
        if (c.oddEven) p += "홀짝 3개씩"
        return p.joinToString(" · ")
    }

    fun rank(j: Judgement) = if (j.rank > 0) "${j.rank}등" else "당첨 없음"

    /** `2등 · 보너스` 병기 포함. */
    fun rankLong(j: Judgement) = rank(j) + if (j.rank == 2) " · 보너스" else ""

    fun cause(c: BlockCause): String = when (c) {
        is BlockCause.FrequencyHeld -> "최근 50회 중 ${c.missing.joinToString(", ")}회 결과를 확인하고 있어 지금은 ${modeName(c.mode)}로 뽑을 수 없습니다."
        is BlockCause.PoolShort -> "${modeName(c.mode)}에서 뺄 숫자를 빼면 ${c.remaining}개만 남아 ${c.need}자리를 채울 수 없습니다."
        is BlockCause.IncludeOddOver -> "꼭 넣을 숫자에 홀수가 ${c.count}개라 홀짝 3개씩을 맞출 수 없습니다."
        is BlockCause.IncludeEvenOver -> "꼭 넣을 숫자에 짝수가 ${c.count}개라 홀짝 3개씩을 맞출 수 없습니다."
        is BlockCause.OddShort -> "남은 후보 중 홀수가 ${c.available}개뿐이라 홀수 ${c.need}개를 채울 수 없습니다."
        is BlockCause.EvenShort -> "남은 후보 중 짝수가 ${c.available}개뿐이라 짝수 ${c.need}개를 채울 수 없습니다."
    }

    fun fix(f: PickFix) = when (f) {
        PickFix.RANDOM -> "무작위로 바꾸기"
        PickFix.ODD_EVEN_OFF -> "홀짝 조건 끄기"
        PickFix.CLEAR_EXCLUDE -> "뺄 숫자 지우기"
        PickFix.CLEAR_INCLUDE -> "꼭 넣을 숫자 지우기"
    }

    const val PROBABILITY_NOTE = "과거 출현 횟수로 뽑을 숫자의 범위를 정합니다.\n1게임의 1등 확률은 모든 조합에서 814만 5,060분의 1입니다."
    const val GAME_LETTERS = "ABCDE"
}
