package kr.lottotto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** TEST-016 (G2). 형식은 추정이므로 실물 샘플 확보 시 케이스를 실물 문자열로 교체한다. */
class TicketQrParserTest {

    @Test
    fun `회차와 게임 5개를 읽는다`() {
        val raw = "http://m.dhlottery.co.kr/?v=1251q010203040506q071219263340m111213141516s202122232425q303132333435" + "1234567890"
        val t = TicketQrParser.parse(raw)!!
        assertEquals(1251, t.round)
        assertEquals(TicketSource.QR, t.source)
        assertEquals(5, t.games.size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), t.games[0])
    }

    @Test
    fun `게임 번호는 오름차순으로 정리한다`() {
        val t = TicketQrParser.parse("https://m.dhlottery.co.kr/qr.do?method=winQr&v=0941m453301020304")!!
        assertEquals(941, t.round)
        assertEquals(listOf(listOf(1, 2, 3, 4, 33, 45)), t.games)
    }

    @Test
    fun `형식이 다르거나 번호 규칙을 어기면 null이다`() {
        assertNull(TicketQrParser.parse("https://example.com"))
        assertNull(TicketQrParser.parse("?v=12"))
        assertNull(TicketQrParser.parse("?v=1251"))
        assertNull(TicketQrParser.parse("?v=1251q010203040546")) // 46
        assertNull(TicketQrParser.parse("?v=1251q010203040505")) // 중복
        assertNull(TicketQrParser.parse("?v=0000q010203040506"))
    }

    @Test
    fun `6게임째가 이어지면 형식 위반이다`() {
        val g = "q010203040506"
        assertNull(TicketQrParser.parse("?v=1251" + g.repeat(6)))
    }

    @Test
    fun `5게임 미만이면 0으로 채운 자리를 건너뛰고 끝 번호를 남긴다`() {
        val t = TicketQrParser.parse("?v=1251q010203040506" + "n000000000000".repeat(4) + "1234567890")!!
        assertEquals(1, t.games.size)
        assertEquals("1234567890", t.serial)
        assertNull(TicketQrParser.parse("?v=1251" + "n000000000000".repeat(5)))
    }
}
