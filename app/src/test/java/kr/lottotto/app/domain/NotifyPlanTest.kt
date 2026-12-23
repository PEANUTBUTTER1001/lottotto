package kr.lottotto.app.domain

import kr.lottotto.app.domain.NotifyPlan.ResultAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant

/** 알림·위젯 시각 계산 (R14~R17·R20). */
class NotifyPlanTest {
    private val r = 1254
    private val sat = DrawSchedule.drawDate(r)
    private fun at(day: Long, h: Int, m: Int = 0): Instant = sat.plusDays(day).atTime(h, m).atZone(DrawSchedule.ZONE).toInstant()

    @Test
    fun `토요일 오후 8시부터는 구매 알림으로 정할 수 없다`() {
        assertTrue(NotifyPlan.buyTimeValid(DayOfWeek.SATURDAY, 19, 50))
        assertFalse(NotifyPlan.buyTimeValid(DayOfWeek.SATURDAY, 20, 0))
        assertTrue(NotifyPlan.buyTimeValid(DayOfWeek.FRIDAY, 23, 50))
    }

    @Test
    fun `지난 시각이면 다음 주로 잡는다`() {
        assertEquals(at(0, 18), NotifyPlan.nextBuy(DayOfWeek.SATURDAY, 18, 0, at(0, 17)).toInstant())
        assertEquals(at(7, 18), NotifyPlan.nextBuy(DayOfWeek.SATURDAY, 18, 0, at(0, 18)).toInstant())
    }

    @Test
    fun `늦게 울려도 판매 중이면 그 회차를 안내하고 마감 뒤면 보내지 않는다`() {
        assertEquals(r, NotifyPlan.buyRound(DayOfWeek.SATURDAY, 18, 0, at(0, 18)))
        assertEquals(r, NotifyPlan.buyRound(DayOfWeek.SATURDAY, 18, 0, at(0, 19, 59)))
        assertNull(NotifyPlan.buyRound(DayOfWeek.SATURDAY, 18, 0, at(0, 20)))
        assertNull(NotifyPlan.buyRound(DayOfWeek.SATURDAY, 18, 0, at(1, 9))) // 꺼 둔 휴대폰을 일요일에 켬
        assertEquals(r + 1, NotifyPlan.buyRound(DayOfWeek.SUNDAY, 10, 0, at(1, 10)))
    }

    @Test
    fun `예약 시각이 지났는데 울리지 못한 알림을 알아낸다`() {
        assertTrue(NotifyPlan.buyOverdue(at(0, 18).toEpochMilli(), at(0, 18, 10)))
        assertFalse(NotifyPlan.buyOverdue(at(0, 18).toEpochMilli(), at(0, 17, 50)))
        assertFalse(NotifyPlan.buyOverdue(null, at(0, 18)))
    }

    @Test
    fun `결과 확인은 토요일 8시 50분부터 30분 간격으로 다음 날 9시까지`() {
        assertEquals(at(0, 20, 50), NotifyPlan.nextCheck(at(0, 12), r - 1))
        assertEquals(at(0, 20, 50), NotifyPlan.nextCheck(at(0, 20, 40), r - 1))
        assertEquals(at(0, 21, 30), NotifyPlan.nextCheck(at(0, 21), r - 1))
        assertEquals(at(1, 9), NotifyPlan.nextCheck(at(1, 8, 45), r - 1))
        assertEquals(at(7, 20, 50), NotifyPlan.nextCheck(at(1, 9), r - 1))
        assertEquals(at(7, 20, 50), NotifyPlan.nextCheck(at(0, 21), r)) // 이미 받음
    }

    @Test
    fun `결과는 회차당 한 번만, 앱에서 본 회차는 알리지 않는다`() {
        assertEquals(ResultAction.RESULT, NotifyPlan.resultAction(at(0, 21), r, r - 1, null))
        assertEquals(ResultAction.NONE, NotifyPlan.resultAction(at(0, 21), r, r, null))
    }

    @Test
    fun `못 받은 안내는 일요일 9시 뒤 한 번만`() {
        assertEquals(ResultAction.NONE, NotifyPlan.resultAction(at(1, 8, 59), r - 1, r - 1, null))
        assertEquals(ResultAction.MISSED, NotifyPlan.resultAction(at(1, 9), r - 1, r - 1, null))
        assertEquals(ResultAction.NONE, NotifyPlan.resultAction(at(1, 10), r - 1, r - 1, r))
    }

    @Test
    fun `위젯은 자정과 추첨 시각과 당첨번호를 내리는 시각에 바뀐다`() {
        assertEquals(DrawSchedule.drawTime(r).toInstant(), NotifyPlan.nextWidgetTick(at(0, 12)))
        assertEquals(at(1, 0), NotifyPlan.nextWidgetTick(at(0, 22)))
        assertEquals(DrawSchedule.drawTime(r).toInstant().plus(Duration.ofDays(2)), NotifyPlan.nextWidgetTick(at(2, 12)))
    }
}
