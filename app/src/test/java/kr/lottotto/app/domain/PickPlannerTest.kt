package kr.lottotto.app.domain

import kr.lottotto.app.TestDraws
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** TEST-001 (FR-001), TEST-002 (FR-002 경계), TEST-005 (빈도 보류). */
class PickPlannerTest {
    private val info = FrequencyCalculator.compute(TestDraws.uniform(1, 60), latest = 60)

    private fun ready(c: PickCondition) = PickPlanner.plan(c, info) as PickPlan.Ready

    @Test
    fun `무작위 뽑기 10000회는 매번 1~45 서로 다른 6개 오름차순이다`() {
        val c = PickCondition()
        val plan = ready(c)
        val rnd = Random(42)
        repeat(10_000) {
            val n = PickPlanner.pick(c, plan, rnd)
            assertEquals(6, n.size)
            assertEquals(6, n.toSet().size)
            assertTrue(n.all { it in 1..45 })
            assertEquals(n.sorted(), n)
        }
    }

    @Test
    fun `꼭 넣을 숫자는 유지하고 뺄 숫자는 나오지 않으며 홀짝 3개씩을 맞춘다`() {
        val c = PickCondition(include = listOf(7, 8), exclude = listOf(1, 2, 3, 44), oddEven = true)
        val plan = ready(c)
        val rnd = Random(7)
        repeat(2_000) {
            val n = PickPlanner.pick(c, plan, rnd)
            assertTrue(n.containsAll(listOf(7, 8)))
            assertTrue(n.none { it in c.exclude })
            assertEquals(3, n.count { it % 2 == 1 })
        }
    }

    @Test
    fun `꼭 넣을 숫자에 홀수가 4개면 홀짝 조건으로 뽑을 수 없다`() {
        val p = PickPlanner.plan(PickCondition(include = listOf(1, 3, 5, 7), oddEven = true), info) as PickPlan.Blocked
        assertEquals(BlockCause.IncludeOddOver(4), p.cause)
        assertEquals(listOf(PickFix.ODD_EVEN_OFF, PickFix.CLEAR_INCLUDE), p.fixes)
    }

    @Test
    fun `뺄 숫자 39개면 남은 6개로 뽑을 수 있다`() {
        val exclude = (1..39).toList()
        val n = PickPlanner.pick(PickCondition(exclude = exclude), ready(PickCondition(exclude = exclude)))
        assertEquals((40..45).toList(), n)
    }

    @Test
    fun `남은 짝수가 부족하면 원인과 수정 목록을 낸다`() {
        val exclude = (1..45).filter { it % 2 == 0 && it > 4 } // 짝수는 2·4만 남김
        val p = PickPlanner.plan(PickCondition(exclude = exclude, oddEven = true), info) as PickPlan.Blocked
        assertEquals(BlockCause.EvenShort(available = 2, need = 3), p.cause)
        assertEquals(listOf(PickFix.ODD_EVEN_OFF, PickFix.CLEAR_EXCLUDE), p.fixes)
    }

    @Test
    fun `빈도 후보에서 뺄 숫자를 빼서 부족하면 무작위와 빼기 지우기를 제안한다`() {
        // 모든 회차가 1~6이므로 HOT 후보는 동점 포함 45개 → 빼기 40개로 5개만 남게 만든다
        val counts = IntArray(46).also { c -> (1..15).forEach { c[it] = 10 } }
        val narrow = FrequencyInfo(11, 60, emptyList(), counts)
        val p = PickPlanner.plan(PickCondition(mode = PickMode.HOT, exclude = (1..10).toList()), narrow) as PickPlan.Blocked
        assertEquals(BlockCause.PoolShort(PickMode.HOT, remaining = 5, need = 6), p.cause)
        assertEquals(listOf(PickFix.RANDOM, PickFix.CLEAR_EXCLUDE), p.fixes)
    }

    @Test
    fun `50회 구간 누락 시 빈도 뽑기는 막고 무작위는 그대로 된다`() {
        val held = FrequencyCalculator.compute(TestDraws.uniform(1, 60) - 30, latest = 60)
        val p = PickPlanner.plan(PickCondition(mode = PickMode.HOT), held) as PickPlan.Blocked
        assertEquals(listOf(PickFix.RANDOM), p.fixes)
        assertTrue(PickPlanner.plan(PickCondition(), held) is PickPlan.Ready)
    }
}
