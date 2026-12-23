package kr.lottotto.app.domain

import kr.lottotto.app.TestDraws
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

/** 저장한 용지 판정·중복·월별 합계 (R7·R9·R11·R12). */
class TicketBookTest {
    private val win = listOf(1, 2, 3, 4, 5, 6)
    private fun draw(round: Int) = TestDraws.draw(round, win, 7)
    private fun ticket(round: Int, vararg games: List<Int>, serial: String = "", source: TicketSource = TicketSource.QR) = Ticket(round, source, games.toList(), serial)

    private val none = listOf(40, 41, 42, 43, 44, 45)
    private val fourth = listOf(1, 2, 3, 4, 40, 41)
    private val fifth = listOf(1, 2, 3, 40, 41, 42)
    private val first = win

    @Test
    fun `확정되지 않은 회차는 판정하지 않는다`() {
        assertNull(TicketBook.judge(listOf(first), null))
        assertNull(TicketBook.summary(1200, listOf(ticket(1200, first)), emptyMap())!!.tally)
    }

    @Test
    fun `등수별 게임 수와 고정 당첨금을 더한다`() {
        val t = TicketBook.judge(listOf(fifth, fourth, fifth, none), draw(1200))!!.tally
        assertEquals(mapOf(4 to 1, 5 to 2), t.byRank)
        assertEquals(60_000L, t.amount)
        assertEquals(4, t.best)
        assertTrue(t.unknownRanks.isEmpty())
    }

    @Test
    fun `당첨금 자료가 없는 등수는 합계에서 빼고 따로 알린다`() {
        val t = TicketBook.judge(listOf(first, fifth), draw(1200))!!.tally
        assertEquals(5_000L, t.amount)
        assertEquals(listOf(1), t.unknownRanks)
    }

    @Test
    fun `같은 QR 용지는 중복이고 끝 번호가 다르면 다른 용지다`() {
        val a = ticket(1200, first, serial = "111")
        assertTrue(TicketBook.isDuplicate(a, listOf(a)))
        assertFalse(TicketBook.isDuplicate(ticket(1200, first, serial = "222"), listOf(a)))
        assertFalse(TicketBook.isDuplicate(ticket(1201, first, serial = "111"), listOf(a)))
    }

    @Test
    fun `직접 입력은 회차와 번호가 같으면 중복이다`() {
        val manual = ticket(1200, first, source = TicketSource.MANUAL)
        assertTrue(TicketBook.isDuplicate(manual, listOf(ticket(1200, first, serial = "111"))))
        assertTrue(TicketBook.isDuplicate(ticket(1200, first, serial = "111"), listOf(manual))) // 직접 입력 뒤 QR로 다시 찍은 경우
        assertFalse(TicketBook.isDuplicate(manual, listOf(ticket(1200, fourth))))
    }

    @Test
    fun `월별 기록은 추첨일이 속한 달로 나누고 최근 달이 앞이다`() {
        val r1 = 1200
        val r2 = generateSequence(r1 + 1) { it + 1 }.first { YearMonth.from(DrawSchedule.drawDate(it)) != YearMonth.from(DrawSchedule.drawDate(r1)) }
        val ms = TicketBook.monthly(listOf(ticket(r1, fourth, none), ticket(r2, fifth)), mapOf(r1 to draw(r1)))
        assertEquals(listOf(r2, r1).map { YearMonth.from(DrawSchedule.drawDate(it)) }, ms.map { it.month })
        assertEquals(1_000L, ms[0].spent)
        assertFalse(ms[0].tally.won) // 아직 결과 없음
        assertEquals(2_000L, ms[1].spent)
        assertEquals(50_000L, ms[1].tally.amount)
    }
}

/** 번호·게임 이름 (R5). */
class ItemNameTest {
    @Test
    fun `공백을 정리하고 비면 이름을 지운다`() {
        assertEquals("가족 생일", ItemName.clean("  가족   생일 "))
        assertNull(ItemName.clean("   "))
        assertNull(ItemName.clean(null))
    }

    @Test
    fun `12자까지이며 그림 문자를 자르지 않는다`() {
        assertEquals("가".repeat(12), ItemName.clean("가".repeat(15)))
        assertEquals("🍀".repeat(12), ItemName.limit("🍀".repeat(13)))
    }
}
