package kr.lottotto.app.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** 알림·위젯 시각 계산 (순수 함수, 모두 한국 시간). */
object NotifyPlan {
    /** 추첨 뒤 첫 확인까지, 그 뒤 확인 간격 (Q2-a). */
    private val FIRST_CHECK: Duration = Duration.ofMinutes(15)
    private val INTERVAL: Duration = Duration.ofMinutes(30)

    /** 토요일은 오후 8시에 판매가 끝나 그 뒤로는 정할 수 없다. */
    fun buyTimeValid(day: DayOfWeek, hour: Int, minute: Int): Boolean =
        day != DayOfWeek.SATURDAY || LocalTime.of(hour, minute) < LocalTime.of(20, 0)

    /** [now] 다음에 오는 구매 알림 시각. */
    fun nextBuy(day: DayOfWeek, hour: Int, minute: Int, now: Instant): ZonedDateTime {
        val z = now.atZone(DrawSchedule.ZONE)
        val t = z.with(TemporalAdjusters.nextOrSame(day)).with(LocalTime.of(hour, minute))
        return if (t.toInstant().isAfter(now)) t else t.plusWeeks(1)
    }

    /** 예약한 구매 알림이 울리지 못한 채 시각이 지났는지 (재부팅·업데이트 뒤 확인용). */
    fun buyOverdue(dueAtMs: Long?, now: Instant): Boolean = dueAtMs != null && dueAtMs <= now.toEpochMilli()

    /** 구매 알림이 안내할 회차. 늦게 울려 그 회차 판매가 이미 끝났으면 null(보내지 않음). */
    fun buyRound(day: DayOfWeek, hour: Int, minute: Int, now: Instant): Int? {
        val planned = nextBuy(day, hour, minute, now).minusWeeks(1).toInstant()
        val round = DrawSchedule.nextRound(planned)
        return round.takeIf { now.isBefore(DrawSchedule.saleClose(it).toInstant()) }
    }

    /** 결과를 기다리는 마지막 시각: 추첨 다음 날 오전 9시. */
    fun resultDeadline(round: Int): Instant = DrawSchedule.drawDate(round).plusDays(1).atTime(9, 0).atZone(DrawSchedule.ZONE).toInstant()

    /** 앱을 닫은 상태에서 다음에 결과를 확인할 시각. [latest]는 반영한 최신 회차. */
    fun nextCheck(now: Instant, latest: Int?): Instant {
        val due = DrawSchedule.scheduledRound(now)
        val nextWeek = first(due + 1)
        if (due < 1 || (latest ?: 0) >= due) return nextWeek
        val first = first(due)
        val deadline = resultDeadline(due)
        return when {
            now.isBefore(first) -> first
            now.isBefore(deadline) -> minOf(now.plus(INTERVAL), deadline)
            else -> nextWeek
        }
    }

    private fun first(round: Int): Instant = DrawSchedule.drawTime(round).toInstant().plus(FIRST_CHECK)

    /** 결과 확인 뒤 할 일. */
    enum class ResultAction { NONE, RESULT, MISSED }

    /**
     * @param seen 앱에서 이미 봤거나 알림을 보낸 최신 회차
     * @param missed 미수신 안내를 이미 보낸 회차
     */
    fun resultAction(now: Instant, latest: Int?, seen: Int?, missed: Int?): ResultAction {
        val due = DrawSchedule.scheduledRound(now)
        return when {
            due < 1 -> ResultAction.NONE
            (latest ?: 0) >= due -> if ((seen ?: 0) >= due) ResultAction.NONE else ResultAction.RESULT
            now.isBefore(resultDeadline(due)) || (missed ?: 0) >= due -> ResultAction.NONE
            else -> ResultAction.MISSED
        }
    }

    /** 위젯 표시가 저절로 바뀌는 다음 시각: 자정(남은 날)과 추첨 시각(결과 확인 중) 중 빠른 쪽. */
    fun nextWidgetTick(now: Instant): Instant {
        val midnight = now.atZone(DrawSchedule.ZONE).toLocalDate().plusDays(1).atStartOfDay(DrawSchedule.ZONE).toInstant()
        val draw = DrawSchedule.drawTime(DrawSchedule.nextRound(now)).toInstant()
        val hide = DrawSchedule.scheduledRound(now).takeIf { it > 0 }?.let { resultHideAt(it) }?.takeIf { it.isAfter(now) }
        return listOfNotNull(midnight, draw, hide).min()
    }

    /** 위젯이 당첨번호를 보여 주는 기간: 추첨 뒤 이틀. */
    fun resultHideAt(round: Int): Instant = DrawSchedule.drawTime(round).toInstant().plus(Duration.ofDays(2))
}
