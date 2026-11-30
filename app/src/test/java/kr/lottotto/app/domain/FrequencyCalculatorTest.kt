package kr.lottotto.app.domain

import kr.lottotto.app.TestDraws
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** TEST-003 (FR-002·FR-003), TEST-005 일부 (DATA-001). */
class FrequencyCalculatorTest {

    @Test
    fun `최근 50회 본번호만 집계하고 보너스는 제외한다`() {
        val draws = TestDraws.uniform(1, 60, listOf(1, 2, 3, 4, 5, 6), bonus = 45)
        val info = FrequencyCalculator.compute(draws, latest = 60)
        assertEquals(11, info.from)
        assertEquals(60, info.to)
        assertEquals(50, info.counts[1])
        assertEquals(0, info.counts[45])
        assertFalse(info.held)
    }

    @Test
    fun `집계 구간에 누락 회차가 있으면 보류한다`() {
        val draws = TestDraws.uniform(1, 60) - 30
        val info = FrequencyCalculator.compute(draws, latest = 60)
        assertTrue(info.held)
        assertEquals(listOf(30), info.missing)
    }

    @Test
    fun `구간 밖 누락은 보류 사유가 아니다`() {
        val draws = TestDraws.uniform(1, 60) - 5
        assertFalse(FrequencyCalculator.compute(draws, latest = 60).held)
    }

    @Test
    fun `15번째와 동점인 번호를 모두 후보에 포함한다`() {
        // 1~14: 3회, 15~20: 2회(동점 6개), 나머지 0회 → 상위 15개 기준 동점 포함 20개
        val counts = IntArray(46).also { c ->
            (1..14).forEach { c[it] = 3 }
            (15..20).forEach { c[it] = 2 }
        }
        val info = FrequencyInfo(1, 50, emptyList(), counts)
        val hot = FrequencyCalculator.candidates(PickMode.HOT, info)
        assertEquals((1..20).toList(), hot)
        assertTrue(hot.size > CANDIDATE_SIZE)
    }

    @Test
    fun `적게 나온 숫자는 출현 0회도 집계해 하위 후보로 쓴다`() {
        val counts = IntArray(46) { if (it in 1..30) 5 else 0 }
        val info = FrequencyInfo(1, 50, emptyList(), counts)
        assertEquals((31..45).toList(), FrequencyCalculator.candidates(PickMode.COLD, info))
    }

    @Test
    fun `무작위 모드는 1~45 전체가 후보다`() {
        val info = FrequencyInfo(1, 50, emptyList(), IntArray(46))
        assertEquals(ALL_NUMBERS, FrequencyCalculator.candidates(PickMode.RANDOM, info))
    }
}
