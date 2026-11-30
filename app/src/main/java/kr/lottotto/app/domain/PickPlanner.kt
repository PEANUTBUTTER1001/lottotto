package kr.lottotto.app.domain

import kotlin.random.Random

/** 조건 충돌 시 사용자에게 제시하는 수정 방법. 원인에 맞는 것만 제공한다. */
enum class PickFix { RANDOM, ODD_EVEN_OFF, CLEAR_EXCLUDE, CLEAR_INCLUDE }

/** 조건으로 뽑을 수 없는 원인. 문구는 UI 계층에서 매핑한다. */
sealed interface BlockCause {
    data class FrequencyHeld(val mode: PickMode, val missing: List<Int>) : BlockCause
    data class PoolShort(val mode: PickMode, val remaining: Int, val need: Int) : BlockCause
    data class IncludeOddOver(val count: Int) : BlockCause
    data class IncludeEvenOver(val count: Int) : BlockCause
    data class OddShort(val available: Int, val need: Int) : BlockCause
    data class EvenShort(val available: Int, val need: Int) : BlockCause
}

sealed interface PickPlan {
    data class Blocked(val cause: BlockCause, val fixes: List<PickFix>) : PickPlan

    /** base=모드 후보 전체, pool=넣기·빼기 제외 후 남은 후보. 홀짝 조건이면 odd·even·nOdd·nEven 사용. */
    data class Ready(
        val base: List<Int>,
        val pool: List<Int>,
        val need: Int,
        val odd: List<Int> = emptyList(),
        val even: List<Int> = emptyList(),
        val nOdd: Int = 0,
        val nEven: Int = 0,
    ) : PickPlan
}

/** 프로토타입 planPick·pickNumbers 1:1 이식. 적용 순서: 넣기 유지 → 빼기 제외 → 남은 자리 후보 → 최종 홀짝. */
object PickPlanner {

    fun plan(c: PickCondition, info: FrequencyInfo): PickPlan {
        if (c.mode != PickMode.RANDOM && info.held) {
            return PickPlan.Blocked(BlockCause.FrequencyHeld(c.mode, info.missing), listOf(PickFix.RANDOM))
        }
        val base = FrequencyCalculator.candidates(c.mode, info)
        val pool = base.filter { it !in c.include && it !in c.exclude }
        val need = 6 - c.include.size
        if (!c.oddEven) {
            if (pool.size < need) {
                val fixes = if (c.mode != PickMode.RANDOM) listOf(PickFix.RANDOM, PickFix.CLEAR_EXCLUDE) else listOf(PickFix.CLEAR_EXCLUDE)
                return PickPlan.Blocked(BlockCause.PoolShort(c.mode, pool.size, need), fixes)
            }
            return PickPlan.Ready(base, pool, need)
        }
        val incOdd = c.include.count { it % 2 == 1 }
        val incEven = c.include.size - incOdd
        if (incOdd > 3) return PickPlan.Blocked(BlockCause.IncludeOddOver(incOdd), listOf(PickFix.ODD_EVEN_OFF, PickFix.CLEAR_INCLUDE))
        if (incEven > 3) return PickPlan.Blocked(BlockCause.IncludeEvenOver(incEven), listOf(PickFix.ODD_EVEN_OFF, PickFix.CLEAR_INCLUDE))
        val odd = pool.filter { it % 2 == 1 }
        val even = pool.filter { it % 2 == 0 }
        val nOdd = 3 - incOdd
        val nEven = 3 - incEven
        val altFix = listOfNotNull(
            if (c.mode != PickMode.RANDOM) PickFix.RANDOM else null,
            PickFix.ODD_EVEN_OFF,
            if (c.exclude.isNotEmpty()) PickFix.CLEAR_EXCLUDE else null,
        )
        if (odd.size < nOdd) return PickPlan.Blocked(BlockCause.OddShort(odd.size, nOdd), altFix)
        if (even.size < nEven) return PickPlan.Blocked(BlockCause.EvenShort(even.size, nEven), altFix)
        return PickPlan.Ready(base, pool, need, odd, even, nOdd, nEven)
    }

    /** 결과는 오름차순 6개. [random]은 테스트에서 시드 고정용. */
    fun pick(c: PickCondition, plan: PickPlan.Ready, random: Random = Random.Default): List<Int> {
        val picked = if (c.oddEven) {
            takeRandom(random, plan.odd, plan.nOdd) + takeRandom(random, plan.even, plan.nEven)
        } else {
            takeRandom(random, plan.pool, plan.need)
        }
        return (c.include + picked).sorted()
    }

    private fun takeRandom(random: Random, pool: List<Int>, k: Int): List<Int> {
        val p = pool.toMutableList()
        return List(k) { p.removeAt(random.nextInt(p.size)) }
    }
}
