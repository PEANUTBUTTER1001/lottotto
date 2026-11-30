package kr.lottotto.app.share

import kr.lottotto.app.TestDraws
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** TEST-010 보조: 공유 글 형식 (단톡방에서 앱 없이 읽기 쉬운지). */
class ShareTextTest {

    @Test
    fun `내가 뽑은 번호는 3개씩 두 줄로 색 동그라미와 함께 보낸다`() {
        val card = ShareText.pickFor(listOf(41, 2, 24, 9, 35, 18), 1252)
        val f = ShareText.FIGURE_SPACE
        val g = ShareText.dot(35)
        val expected = """
            🎱 내가 뽑은 로또 번호
            1252회 · 11월 28일(토) 추첨

            🟡 ${f}2   🟡 ${f}9   🔵 18
            🔴 24   $g 35   🟢 41
        """.trimIndent()
        assertEquals(expected, ShareText.body(card))
    }

    @Test
    fun `한 자리 수는 0을 붙이지 않고 숫자 폭 공백으로 두 자리 칸에 맞춘다`() {
        val f = ShareText.FIGURE_SPACE
        assertEquals("🟡 ${f}2", ShareText.ball(2))
        assertEquals("🔵 18", ShareText.ball(18))
        assertFalse(ShareText.ball(2).contains("02"))
        // 두 줄의 각 칸 글자 수가 같아야 세로로 정렬된다
        val rows = ShareText.numberLines(listOf(2, 9, 18, 24, 35, 41)).lines()
        assertEquals(rows[0].length, rows[1].length)
    }

    @Test
    fun `당첨번호는 보너스와 출처를 따로 줄에 둔다`() {
        val card = ShareCard.Result(TestDraws.draw(1251, listOf(14, 18, 19, 29, 40, 45), 1))
        val body = ShareText.body(card)
        assertTrue(body.startsWith("🎱 로또 1251회 당첨번호\n2026년 11월 21일(토) 추첨"))
        val f = ShareText.FIGURE_SPACE
        val g = ShareText.dot(40)
        assertTrue(body.contains("🔵 14   🔵 18   🔵 19\n🔴 29   $g 40   🟢 45"))
        assertTrue(body.contains("➕ 보너스  🟡 ${f}1"))
        assertTrue(body.endsWith("출처: 동행복권"))
    }

    @Test
    fun `카카오 텍스트 템플릿 한도 200자 안에 들어간다`() {
        val pick = ShareText.pickFor((40..45).toList(), 9999)
        val result = ShareCard.Result(TestDraws.draw(1251, listOf(40, 41, 42, 43, 44, 45), 39))
        val five = ShareText.gamesFor(List(5) { (40..45).toList() }, 9999)
        assertTrue(ShareText.body(pick).length <= 200)
        assertTrue(ShareText.body(result).length <= 200)
        assertTrue(ShareText.body(five).length <= 200)
    }

    @Test
    fun `5회 뽑기는 게임마다 한 줄로 글자와 함께 보낸다`() {
        val f = ShareText.FIGURE_SPACE
        val card = ShareText.gamesFor(listOf(listOf(2, 9, 18, 24, 35, 41), listOf(1, 10, 20, 30, 40, 45)), 1252)
        val expected = """
            🎱 내가 뽑은 로또 번호 2게임
            1252회 · 11월 28일(토) 추첨

            A   ${f}2  ${f}9  18  24  35  41
            B   ${f}1  10  20  30  40  45
        """.trimIndent()
        assertEquals(expected, ShareText.body(card))
        // 각 줄의 글자 수가 같아야 세로로 정렬된다
        val rows = ShareText.gameLines(card.games).lines()
        assertEquals(rows[0].length, rows[1].length)
    }

    @Test
    fun `기본 공유는 설치 링크를 맨 아래 한 줄로 붙이고 추적값은 짧게 쓴다`() {
        val text = ShareText.withInstallLink(ShareText.pickFor(listOf(1, 2, 3, 4, 5, 6), 1252))
        val lines = text.lines()
        assertEquals("📲 로또또 안드로이드 앱 설치", lines[lines.size - 2])
        assertEquals(
            "https://play.google.com/store/apps/details?id=kr.lottotto.app&referrer=utm_source%3Dkakao%26utm_content%3Dpick",
            lines.last(),
        )
        assertFalse(text.contains("utm_medium"))
    }

    @Test
    fun `공 색 규칙과 같은 동그라미를 쓴다`() {
        assertEquals(listOf("🟡", "🟡", "🔵", "🔴", "⚪️", "🟢"), listOf(1, 10, 11, 30, 40, 41).map(ShareText::dot))
        // 모든 동그라미가 이모지로 그려지도록 같은 글자 수여야 줄이 맞는다
        assertEquals(1, listOf(1, 11, 21, 31, 41).map { ShareText.dot(it).length }.toSet().size)
    }
}
