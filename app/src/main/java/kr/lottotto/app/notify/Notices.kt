package kr.lottotto.app.notify

import kr.lottotto.app.domain.Draw
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.RoundSummary
import kr.lottotto.app.ui.format.Fmt

/** 알림 한 건의 내용. [numbers]는 접힌 상태·잠금화면용 당첨번호 한 줄, [detail]은 내 용지 결과 한 줄. */
data class Notice(val title: String, val numbers: String, val detail: String? = null, val opensTickets: Boolean = false) {
    val full: String get() = listOfNotNull(numbers, detail).joinToString("\n")
}

/** 알림 문구 (순수 함수, BIZ-001: 구매를 권하지 않고 사실만 안내). */
object Notices {
    fun buy(round: Int) = Notice("${round}회 판매 마감 안내", "${Fmt.mdw(DrawSchedule.drawDate(round))} 오후 8시에 판매가 끝납니다.")

    fun result(draw: Draw, mine: RoundSummary?, showNumbers: Boolean): Notice {
        val title = "${draw.round}회 결과가 나왔습니다"
        if (!showNumbers) return Notice(title, "눌러서 확인하세요", opensTickets = mine != null)
        return Notice(
            title,
            "${draw.numbers.joinToString(", ")} + 보너스 ${draw.bonus}",
            mine?.tally?.let { "내 용지 ${mine.tickets}장 · ${Fmt.tallyWithAmount(it)}" },
            opensTickets = mine != null,
        )
    }

    fun missed(round: Int) = Notice("${round}회 추첨이 끝났습니다", "아직 결과를 받지 못했습니다. 앱을 열어 확인해 주세요.")
}
