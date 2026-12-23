package kr.lottotto.app.notify

import kr.lottotto.app.TestDraws
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.Ticket
import kr.lottotto.app.domain.TicketBook
import kr.lottotto.app.domain.TicketSource
import kr.lottotto.app.widget.WidgetModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

/** 알림 문구와 위젯 내용 (R15~R17·R20). */
class NoticesTest {
    private val r = 1254
    private val draw = TestDraws.draw(r, listOf(1, 2, 3, 4, 5, 6), 7)
    private val tickets = listOf(Ticket(r, TicketSource.QR, listOf(listOf(1, 2, 3, 40, 41, 42), listOf(1, 2, 3, 4, 41, 42))))
    private val draws = mapOf(r - 1 to draw.copy(round = r - 1), r to draw)
    private val drawAt = DrawSchedule.drawTime(r).toInstant()

    @Test
    fun `번호 표시를 켜면 당첨번호와 내 용지 결과가 나온다`() {
        val n = Notices.result(draw, TicketBook.summary(r, tickets, draws), true)
        assertEquals("${r}회 결과가 나왔습니다", n.title)
        assertEquals("1, 2, 3, 4, 5, 6 + 보너스 7", n.numbers)
        assertEquals("내 용지 1장 · 4등 1게임 · 5등 1게임 · 55,000원", n.detail)
        assertTrue(n.opensTickets)
    }

    @Test
    fun `번호 표시를 끄면 결과가 나왔다는 것만 알린다`() {
        val n = Notices.result(draw, TicketBook.summary(r, tickets, draws), false)
        assertEquals("눌러서 확인하세요", n.full)
    }

    @Test
    fun `낙첨과 당첨금 미확인을 구분한다`() {
        fun detail(g: List<Int>) = Notices.result(draw, TicketBook.summary(r, listOf(Ticket(r, TicketSource.QR, listOf(g))), draws), true).detail
        assertEquals("내 용지 1장 · 낙첨", detail(listOf(40, 41, 42, 43, 44, 45)))
        assertEquals("내 용지 1장 · 1등 1게임 · 당첨금 확인 중", detail(listOf(1, 2, 3, 4, 5, 6)))
        assertNull(Notices.result(draw, null, true).detail)
    }

    @Test
    fun `위젯은 남은 날, 확인 중, 당첨번호 순서로 바뀐다`() {
        val old = draws - r
        assertEquals("1일 남았습니다", WidgetModel.of(drawAt.minus(Duration.ofDays(1)), old, tickets).headline)
        assertEquals("오늘 추첨합니다", WidgetModel.of(drawAt.minusSeconds(60), old, tickets).headline)
        assertEquals("결과 확인 중", WidgetModel.of(drawAt.plusSeconds(60), old, tickets).headline)
        val done = WidgetModel.of(drawAt.plusSeconds(3600), draws, tickets)
        assertEquals(draw.numbers, done.numbers)
        assertTrue(done.win && done.hasTickets)
        val later = WidgetModel.of(drawAt.plus(Duration.ofDays(2)), draws, tickets)
        assertTrue(later.numbers.isEmpty())
        assertFalse(later.hasTickets)
    }
}
