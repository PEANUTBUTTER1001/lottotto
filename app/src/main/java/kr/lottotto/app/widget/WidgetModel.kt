package kr.lottotto.app.widget

import kr.lottotto.app.domain.Draw
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.NotifyPlan
import kr.lottotto.app.domain.Ticket
import kr.lottotto.app.domain.TicketBook
import kr.lottotto.app.ui.format.Fmt
import java.time.Instant
import java.time.temporal.ChronoUnit

/** 위젯에 보여 줄 내용 (R20). [numbers]가 있으면 당첨번호를, 없으면 [headline]을 크게 보여 준다. */
data class WidgetModel(
    val caption: String,
    val headline: String,
    val line: String,
    val win: Boolean = false,
    val numbers: List<Int> = emptyList(),
    val bonus: Int? = null,
    val hasTickets: Boolean = false,
) {
    companion object {
        /** 추첨 뒤 이틀은 당첨번호, 결과가 늦으면 확인 중, 그 밖에는 다음 추첨까지 남은 날. */
        fun of(now: Instant, draws: Map<Int, Draw>, tickets: List<Ticket>): WidgetModel {
            val latest = draws.keys.maxOrNull()?.let { draws[it] }
            val next = DrawSchedule.nextRound(now)
            val nextDate = DrawSchedule.drawDate(next)
            if (latest != null && now.isBefore(NotifyPlan.resultHideAt(latest.round))) {
                val s = TicketBook.summary(latest.round, tickets, draws)
                return WidgetModel(
                    "${latest.round}회 당첨번호", "",
                    s?.tally?.let { "내 용지 ${s.tickets}장 · ${Fmt.tallyWithAmount(it)}" } ?: "다음 추첨 ${next}회 · ${Fmt.mdw(nextDate)}",
                    win = s?.tally?.won == true, numbers = latest.numbers, bonus = latest.bonus, hasTickets = s != null,
                )
            }
            val due = next - 1
            if (latest != null && due > latest.round) {
                val s = TicketBook.summary(due, tickets, draws)
                return WidgetModel(
                    "${due}회 · ${Fmt.mdw(DrawSchedule.drawDate(due))}", "결과 확인 중",
                    s?.let { "내 용지 ${it.tickets}장" } ?: "확인되면 여기에 나옵니다", hasTickets = s != null,
                )
            }
            val left = ChronoUnit.DAYS.between(now.atZone(DrawSchedule.ZONE).toLocalDate(), nextDate)
            val s = TicketBook.summary(next, tickets, draws)
            return WidgetModel(
                "${next}회 · ${Fmt.mdw(nextDate)} 추첨", if (left == 0L) "오늘 추첨합니다" else "${left}일 남았습니다",
                s?.let { "내 용지 ${it.tickets}장 · 추첨 대기" } ?: "저장한 용지가 없습니다", hasTickets = s != null,
            )
        }
    }
}
