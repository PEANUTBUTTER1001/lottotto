package kr.lottotto.app.ui

import kr.lottotto.app.domain.PickCondition
import kr.lottotto.app.domain.PickFix
import kr.lottotto.app.domain.PickMode
import kr.lottotto.app.ui.format.Fmt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** TEST-002 (조건 입력 한도·이동), TEST-008 (직접 입력 경계). */
class EditorsTest {

    @Test
    fun `꼭 넣을 숫자는 5개까지이고 6번째는 안내한다`() {
        var c = PickCondition()
        (1..5).forEach { c = CondEditor.toggle(c, PickTarget.INCLUDE, it).cond }
        val r = CondEditor.toggle(c, PickTarget.INCLUDE, 6)
        assertEquals(listOf(1, 2, 3, 4, 5), r.cond.include)
        assertEquals("꼭 넣을 숫자는 5개까지 고를 수 있습니다.", r.msg)
    }

    @Test
    fun `뺄 숫자는 39개까지이고 40번째는 안내한다`() {
        var c = PickCondition()
        (1..39).forEach { c = CondEditor.toggle(c, PickTarget.EXCLUDE, it).cond }
        val r = CondEditor.toggle(c, PickTarget.EXCLUDE, 40)
        assertEquals(39, r.cond.exclude.size)
        assertEquals("6개를 뽑을 숫자는 남겨 두어야 합니다.", r.msg)
    }

    @Test
    fun `다른 쪽에 지정된 숫자를 누르면 현재 쪽으로 옮긴다`() {
        val c = CondEditor.toggle(PickCondition(), PickTarget.INCLUDE, 7).cond
        val moved = CondEditor.toggle(c, PickTarget.EXCLUDE, 7).cond
        assertEquals(emptyList<Int>(), moved.include)
        assertEquals(listOf(7), moved.exclude)
        val back = CondEditor.toggle(moved, PickTarget.INCLUDE, 7).cond
        assertEquals(listOf(7), back.include)
        assertEquals(emptyList<Int>(), back.exclude)
    }

    @Test
    fun `수정 버튼은 원인 조건만 바꾼다`() {
        val c = PickCondition(PickMode.HOT, listOf(1), listOf(2), true)
        assertEquals(PickMode.RANDOM, CondEditor.applyFix(c, PickFix.RANDOM).mode)
        assertFalse(CondEditor.applyFix(c, PickFix.ODD_EVEN_OFF).oddEven)
        assertTrue(CondEditor.applyFix(c, PickFix.CLEAR_EXCLUDE).exclude.isEmpty())
        assertTrue(CondEditor.applyFix(c, PickFix.CLEAR_INCLUDE).include.isEmpty())
    }

    @Test
    fun `직접 입력은 5게임까지 추가되고 게임당 7번째 숫자는 거부한다`() {
        var m = ManualInput(round = 1251)
        repeat(6) { m = m.add() }
        assertEquals(5, m.games.size)
        assertFalse(m.canAdd)
        m = m.select(0)
        (1..6).forEach { m = m.toggle(it) }
        m = m.toggle(7)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), m.games[0])
        assertEquals("한 게임에 6개까지 고를 수 있습니다.", m.msg)
        assertFalse(m.complete)
    }

    @Test
    fun `모든 게임에 6개가 차야 결과 확인이 가능하고 게임 빼기 지우기가 동작한다`() {
        var m = ManualInput(round = 1251)
        (1..6).forEach { m = m.toggle(it) }
        assertTrue(m.complete)
        m = m.add()
        assertFalse(m.complete)
        m = m.removeActive()
        assertEquals(1, m.games.size)
        assertTrue(m.complete)
        m = m.clearActive()
        assertTrue(m.games[0].isEmpty())
        assertNull(m.msg)
    }

    @Test
    fun `적용 기준 문구는 프로토타입과 같다`() {
        assertEquals("1~45 전체에서 뽑음", Fmt.criteria(PickCondition(), 45))
        assertEquals(
            "최근 50회 · 많이 나온 숫자 16개에서 뽑음 · 꼭 넣은 숫자 7, 21 · 뺀 숫자 3 · 홀짝 3개씩",
            Fmt.criteria(PickCondition(PickMode.HOT, listOf(7, 21), listOf(3), true), 16),
        )
        assertEquals("많이 나온 숫자 · 넣기 7 · 홀짝 3개씩", Fmt.criteriaShort(PickCondition(PickMode.HOT, listOf(7), oddEven = true)))
    }

    @Test
    fun `게임 묶음은 빈 게임을 빼고 덜 고른 게임이 있으면 저장할 수 없다`() {
        val full = listOf(6, 5, 4, 3, 2, 1)
        val m = ManualInput(round = 1200, games = listOf(full, emptyList(), full, emptyList(), emptyList()), mode = ManualMode.GAME)
        assertTrue(m.complete)
        assertEquals(listOf(full.sorted(), full.sorted()), m.filled)
        val partial = m.copy(games = m.games.toMutableList().also { it[1] = listOf(7) })
        assertFalse(partial.complete)
        assertEquals(1, partial.partial)
        assertFalse(m.copy(games = List(5) { emptyList() }).complete)
        assertFalse(m.copy(mode = ManualMode.SAVE).complete)
    }
}
