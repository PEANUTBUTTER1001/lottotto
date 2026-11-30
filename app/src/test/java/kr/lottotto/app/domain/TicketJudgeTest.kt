package kr.lottotto.app.domain

import kr.lottotto.app.TestDraws
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** TEST-004 (FR-004·FR-005), TEST-005 (미확정 회차 판정 거부). */
class TicketJudgeTest {
    private val draw = TestDraws.draw(1251, listOf(3, 11, 17, 24, 38, 42), bonus = 7)

    private fun rank(vararg n: Int) = TicketJudge.judge(n.toList(), draw).rank

    @Test
    fun `일치 개수와 보너스로 등수를 판정한다`() {
        assertEquals(1, rank(3, 11, 17, 24, 38, 42))
        assertEquals(2, rank(3, 11, 17, 24, 38, 7))
        assertEquals(3, rank(3, 11, 17, 24, 38, 1))
        assertEquals(4, rank(3, 11, 17, 24, 1, 2))
        assertEquals(5, rank(3, 11, 17, 1, 2, 4))
        assertEquals(0, rank(3, 11, 1, 2, 4, 5))
    }

    @Test
    fun `맞은 숫자 집합과 개수를 돌려준다`() {
        val j = TicketJudge.judge(listOf(3, 11, 1, 2, 4, 7), draw)
        assertEquals(setOf(3, 11), j.hits)
        assertEquals(2, j.matchCount)
        assertTrue(j.bonusHit)
        assertEquals(0, j.rank)
    }

    @Test
    fun `확정되지 않은 회차는 판정하지 않는다`() {
        assertNull(TicketJudge.judgeOrNull(listOf(1, 2, 3, 4, 5, 6), 1252, mapOf(1251 to draw)))
    }

    @Test
    fun `4등과 5등만 고정 당첨금을 표시한다`() {
        assertEquals(setOf(4, 5), TicketJudge.FIXED_PRIZE.keys)
    }
}
