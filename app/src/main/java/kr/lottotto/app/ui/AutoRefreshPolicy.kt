package kr.lottotto.app.ui

import java.time.Duration
import java.time.Instant

/**
 * 당첨번호 자동 조회 규칙 (ADR-010 보완).
 * - 같은 대상 회차(추첨이 끝난 가장 최근 회차)에 대해 최대 [maxAttempts]회까지만 자동 조회한다.
 * - 직전 자동 조회 뒤 [interval]이 지나야 다음 자동 조회를 한다.
 * - 오프라인이거나 조회가 필요 없으면 조회하지 않고 횟수에도 넣지 않는다.
 * - 앱이 다시 화면에 보이면 [reset]으로 횟수를 0으로 되돌린다(새로 실행·백그라운드 복귀).
 * 수동 `새로 확인`은 이 규칙을 거치지 않는다.
 */
class AutoRefreshPolicy(
    private val maxAttempts: Int = MAX_ATTEMPTS,
    private val interval: Duration = Duration.ofMinutes(10),
) {
    private var target: Int? = null
    private var attempts = 0
    private var last: Instant = Instant.EPOCH

    /** 이번 대상 회차의 자동 조회 횟수를 다 썼는지. */
    val exhausted: Boolean get() = attempts >= maxAttempts

    /** 지금 자동 조회할지 판단한다. 대상 회차가 바뀌면 횟수를 새로 센다. */
    fun shouldRun(now: Instant, targetRound: Int, needed: Boolean, online: Boolean): Boolean {
        if (target != targetRound) {
            target = targetRound
            attempts = 0
            last = Instant.EPOCH
        }
        if (!needed || !online || exhausted) return false
        return !now.isBefore(last.plus(interval))
    }

    /** 자동 조회를 실행했음을 기록한다. */
    fun recordAttempt(now: Instant) {
        attempts++
        last = now
    }

    /** 앱이 다시 화면에 보일 때: 횟수·간격을 초기화해 곧바로 1회 조회할 수 있게 한다. */
    fun reset() {
        attempts = 0
        last = Instant.EPOCH
    }

    companion object {
        const val MAX_ATTEMPTS = 5
    }
}
