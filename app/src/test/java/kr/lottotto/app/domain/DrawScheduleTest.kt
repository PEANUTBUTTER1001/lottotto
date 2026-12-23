package kr.lottotto.app.domain

import org.junit.Assert.assertEquals
import kr.lottotto.app.ui.format.Fmt
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/** TEST-015 (G1): 회차 일정·결과 확인 중 상태. */
class DrawScheduleTest {
    private fun kst(y: Int, mo: Int, d: Int, h: Int, mi: Int): Instant =
        LocalDateTime.of(y, mo, d, h, mi).atZone(DrawSchedule.ZONE).toInstant()

    @Test
    fun `1회는 2002년 12월 7일이고 매주 토요일이다`() {
        assertEquals(LocalDate.of(2002, 12, 7), DrawSchedule.drawDate(1))
        assertEquals(LocalDate.of(2026, 11, 21), DrawSchedule.drawDate(1251))
        assertEquals(LocalDate.of(2026, 11, 28), DrawSchedule.drawDate(1252))
    }

    @Test
    fun `추첨 시각 전후로 최근 회차와 다음 회차가 바뀐다`() {
        val before = kst(2026, 11, 28, 20, 34)
        val after = kst(2026, 11, 28, 20, 35)
        assertEquals(1251, DrawSchedule.scheduledRound(before))
        assertEquals(1252, DrawSchedule.nextRound(before))
        assertEquals(1252, DrawSchedule.scheduledRound(after))
        assertEquals(1253, DrawSchedule.nextRound(after))
    }

    @Test
    fun `구매 남은 시간은 하루 이상이면 일과 시간, 하루 안이면 시간과 분으로 보인다`() {
        fun left(d: Int, h: Int, mi: Int) = Fmt.saleLeft(DrawSchedule.saleRemaining(kst(2026, 11, d, h, mi)))
        assertEquals("2일 8시간", left(26, 11, 30)) // 목요일
        assertEquals("1일 0시간", left(27, 20, 0)) // 마감 정확히 하루 전
        assertEquals("23시간 59분", left(27, 20, 1))
        assertEquals("0시간 1분", left(28, 19, 59))
        assertEquals("판매 마감", left(28, 20, 0))
        assertEquals("판매 마감", left(28, 20, 34))
        assertEquals("6일 23시간", left(28, 20, 35)) // 추첨 뒤에는 다음 회차 기준
    }

    @Test
    fun `추첨이 끝났는데 결과가 없으면 확인 중이다`() {
        val after = kst(2026, 11, 28, 21, 0)
        assertEquals(DrawStatus.Checking(1252), DrawStatus.resolve(true, 1251, null, after))
        assertEquals(DrawStatus.Ok, DrawStatus.resolve(true, 1252, null, after))
    }

    @Test
    fun `상태 우선순위는 첫 로딩 다음 실패 다음 확인 중이다`() {
        val after = kst(2026, 11, 28, 21, 0)
        assertEquals(DrawStatus.Initial, DrawStatus.resolve(false, null, "x", after))
        assertEquals(DrawStatus.Error("x"), DrawStatus.resolve(true, 1251, "x", after))
    }
}
