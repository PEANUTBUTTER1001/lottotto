package kr.lottotto.app.domain

/**
 * 종이 복권 QR 문자열 해석 (G2).
 *
 * 형식(추정, 실물 샘플로 확정 필요 — TEST-007):
 * `...?v=` + 회차 4자리 + 게임마다 [영문 1자(m·q·s 등 선택 방식) + 두 자리 숫자 6개] 반복 + 나머지(일련번호, 같은 용지 구분용).
 * 예: `http://m.dhlottery.co.kr/?v=1251q010203040506m071219263340...`
 * 5게임보다 적게 산 용지는 사지 않은 게임 자리가 `n000000000000`처럼 0으로 채워진 것으로 보고 건너뛴다 (R13, 실물 확인 필요).
 *
 * 형식이 다르거나 번호가 규칙(1~45, 서로 다른 6개)에 맞지 않으면 null을 반환해 `QR을 읽지 못했습니다`로 처리한다.
 */
object TicketQrParser {
    private val GAME = Regex("^[A-Za-z](\\d{12})")

    fun parse(raw: String): Ticket? {
        val v = extractV(raw.trim()) ?: return null
        if (v.length < 4 || !v.substring(0, 4).all(Char::isDigit)) return null
        val round = v.substring(0, 4).toInt()
        if (round < 1) return null
        var rest = v.substring(4)
        val games = mutableListOf<List<Int>>()
        var slots = 0
        while (slots < MAX_GAMES) {
            val m = GAME.find(rest) ?: break
            slots++
            rest = rest.substring(m.value.length)
            if (m.groupValues[1].all { it == '0' }) continue
            val nums = m.groupValues[1].chunked(2).map(String::toInt)
            if (nums.any { it !in 1..45 } || nums.toSet().size != 6) return null
            games += nums.sorted()
        }
        if (games.isEmpty()) return null
        // 6게임째가 이어지면 형식 위반(한 장 최대 5게임)
        if (GAME.find(rest) != null) return null
        return Ticket(round, TicketSource.QR, games, serial = rest)
    }

    private fun extractV(s: String): String? {
        val idx = s.indexOf("v=")
        if (idx < 0) return null
        val start = idx + 2
        val end = s.indexOf('&', start).let { if (it < 0) s.length else it }
        return s.substring(start, end)
    }
}
