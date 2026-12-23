package kr.lottotto.app.ui

import kr.lottotto.app.domain.MAX_EXCLUDE
import kr.lottotto.app.domain.MAX_GAMES
import kr.lottotto.app.domain.MAX_INCLUDE
import kr.lottotto.app.domain.PickCondition
import kr.lottotto.app.domain.PickFix
import kr.lottotto.app.domain.PickMode

enum class PickTarget { INCLUDE, EXCLUDE }

/** 조건 시트 숫자판 편집 (프로토타입 toggleNum·condFix 1:1). 순수 함수 — TEST-002. */
object CondEditor {
    data class Result(val cond: PickCondition, val msg: String? = null)

    fun toggle(c: PickCondition, target: PickTarget, n: Int): Result {
        val inc = c.include
        val exc = c.exclude
        return when {
            n in inc -> {
                val nextInc = inc - n
                if (target == PickTarget.EXCLUDE) Result(c.copy(include = nextInc, exclude = (exc + n).sorted()))
                else Result(c.copy(include = nextInc))
            }
            n in exc -> {
                val nextExc = exc - n
                if (target == PickTarget.INCLUDE) {
                    if (inc.size >= MAX_INCLUDE) Result(c.copy(exclude = nextExc), "꼭 넣을 숫자는 ${MAX_INCLUDE}개까지 고를 수 있습니다.")
                    else Result(c.copy(include = (inc + n).sorted(), exclude = nextExc))
                } else {
                    Result(c.copy(exclude = nextExc))
                }
            }
            target == PickTarget.INCLUDE ->
                if (inc.size >= MAX_INCLUDE) Result(c, "꼭 넣을 숫자는 ${MAX_INCLUDE}개까지 고를 수 있습니다.")
                else Result(c.copy(include = (inc + n).sorted()))
            else ->
                if (exc.size >= MAX_EXCLUDE) Result(c, "6개를 뽑을 숫자는 남겨 두어야 합니다.")
                else Result(c.copy(exclude = (exc + n).sorted()))
        }
    }

    fun applyFix(c: PickCondition, f: PickFix): PickCondition = when (f) {
        PickFix.RANDOM -> c.copy(mode = PickMode.RANDOM)
        PickFix.ODD_EVEN_OFF -> c.copy(oddEven = false)
        PickFix.CLEAR_EXCLUDE -> c.copy(exclude = emptyList())
        PickFix.CLEAR_INCLUDE -> c.copy(include = emptyList())
    }
}

/** 직접 입력 화면의 쓰임: 바로 확인 · 구매한 용지 저장 · 게임 묶음 저장. */
enum class ManualMode { CHECK, SAVE, GAME }

/** 직접 입력 상태 (A~E 최대 5게임). 순수 함수 — TEST-008. */
data class ManualInput(
    val round: Int,
    val games: List<List<Int>> = listOf(emptyList()),
    val active: Int = 0,
    val msg: String? = null,
    val mode: ManualMode = ManualMode.CHECK,
) {
    /** 저장·확인할 게임. 게임 묶음은 비워 둔 게임을 뺀다 (R3). */
    val filled: List<List<Int>> get() = (if (mode == ManualMode.GAME) games.filter { it.isNotEmpty() } else games).map { it.sorted() }

    val complete: Boolean get() = filled.isNotEmpty() && filled.all { it.size == 6 }

    /** 숫자를 덜 고른 첫 게임 (게임 묶음 안내용). */
    val partial: Int? get() = games.indexOfFirst { it.isNotEmpty() && it.size < 6 }.takeIf { it >= 0 }

    val canAdd: Boolean get() = games.size < MAX_GAMES

    fun select(i: Int) = copy(active = i.coerceIn(0, games.lastIndex), msg = null)

    fun add(): ManualInput = if (!canAdd) this else copy(games = games + listOf(emptyList()), active = games.size, msg = null)

    fun removeActive(): ManualInput {
        if (games.size < 2) return this
        val next = games.toMutableList().apply { removeAt(active) }
        return copy(games = next, active = maxOf(0, active - 1), msg = null)
    }

    fun clearActive() = copy(games = games.mapIndexed { i, g -> if (i == active) emptyList() else g }, msg = null)

    fun toggle(n: Int): ManualInput {
        val g = games[active]
        return when {
            n in g -> copy(games = replaceActive(g - n), msg = null)
            g.size >= 6 -> copy(msg = "한 게임에 6개까지 고를 수 있습니다.")
            else -> copy(games = replaceActive(g + n), msg = null)
        }
    }

    private fun replaceActive(g: List<Int>) = games.mapIndexed { i, x -> if (i == active) g else x }
}
