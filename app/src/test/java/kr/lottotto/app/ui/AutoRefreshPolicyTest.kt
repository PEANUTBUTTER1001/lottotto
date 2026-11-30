package kr.lottotto.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** 자동 조회 규칙 (ADR-010 보완): 회차별 최대 5회·10분 간격·재진입 초기화·오프라인/불필요 시 미조회. */
class AutoRefreshPolicyTest {
    private val t0 = Instant.parse("2026-12-05T11:40:00Z") // 1253회 추첨(20:35 KST) 직후
    private fun at(min: Long) = t0.plus(Duration.ofMinutes(min))

    /** [p]로 0분부터 [untilMin]분까지 1분마다 판단해 실제 조회 횟수를 센다. */
    private fun runFor(p: AutoRefreshPolicy, untilMin: Long, round: Int = 1253): Int {
        var n = 0
        for (m in 0..untilMin) {
            if (p.shouldRun(at(m), round, needed = true, online = true)) {
                p.recordAttempt(at(m))
                n++
            }
        }
        return n
    }

    @Test
    fun `같은 회차는 10분 간격으로 최대 5회까지만 자동 조회한다`() {
        val p = AutoRefreshPolicy()
        assertTrue(runFor(p, 300) == 5)
        assertTrue(p.exhausted)
    }

    @Test
    fun `다시 화면에 보이면 횟수를 초기화하고 바로 조회한다`() {
        val p = AutoRefreshPolicy()
        runFor(p, 100)
        assertTrue(p.exhausted)
        p.reset()
        assertFalse(p.exhausted)
        assertTrue(p.shouldRun(at(101), 1253, needed = true, online = true))
    }

    @Test
    fun `대상 회차가 바뀌면 횟수를 새로 센다`() {
        val p = AutoRefreshPolicy()
        runFor(p, 100)
        assertTrue(p.shouldRun(at(200), 1254, needed = true, online = true))
        assertFalse(p.exhausted)
    }

    @Test
    fun `조회가 필요 없거나 오프라인이면 조회하지 않고 횟수에도 넣지 않는다`() {
        val p = AutoRefreshPolicy()
        assertFalse(p.shouldRun(at(0), 1253, needed = false, online = true))
        assertFalse(p.shouldRun(at(0), 1253, needed = true, online = false))
        assertFalse(p.exhausted)
        // 연결이 돌아오면 바로 조회
        assertTrue(p.shouldRun(at(1), 1253, needed = true, online = true))
    }

    @Test
    fun `직전 조회 뒤 10분이 지나기 전에는 다시 조회하지 않는다`() {
        val p = AutoRefreshPolicy()
        assertTrue(p.shouldRun(at(0), 1253, needed = true, online = true))
        p.recordAttempt(at(0))
        assertFalse(p.shouldRun(at(9), 1253, needed = true, online = true))
        assertTrue(p.shouldRun(at(10), 1253, needed = true, online = true))
    }
}
