package kr.lottotto.app.domain

import java.time.YearMonth

/** 게임 여러 개의 판정 합계. [byRank]는 등수 → 게임 수(높은 등수부터). */
data class RankTally(
    val byRank: Map<Int, Int>,
    /** 금액을 아는 등수만 더한 당첨금(세금 빼기 전). */
    val amount: Long,
    /** 당첨됐지만 당첨금 자료가 아직 없는 등수. 비어 있지 않으면 [amount]는 전체 금액이 아니다. */
    val unknownRanks: List<Int>,
) {
    val won: Boolean get() = byRank.isNotEmpty()
    val best: Int? get() = byRank.keys.minOrNull()

    operator fun plus(o: RankTally) = RankTally(
        (byRank.keys + o.byRank.keys).sorted().associateWith { (byRank[it] ?: 0) + (o.byRank[it] ?: 0) },
        amount + o.amount,
        (unknownRanks + o.unknownRanks).distinct().sorted(),
    )

    companion object {
        val NONE = RankTally(emptyMap(), 0L, emptyList())
    }
}

/** 용지 한 장의 결과. */
data class TicketResult(val judgements: List<Judgement>, val tally: RankTally)

/** 한 회차에 저장한 용지 요약 (알림·위젯). [tally]가 null이면 아직 결과 없음. */
data class RoundSummary(val round: Int, val tickets: Int, val tally: RankTally?)

/** 월별 구매·당첨 합계. 추첨일이 속한 달 기준. */
data class MonthRecord(val month: YearMonth, val tickets: List<Ticket>, val games: Int, val spent: Long, val tally: RankTally)

/** 저장한 용지 규칙: 판정·중복·월별 합계 (순수 함수). */
object TicketBook {
    const val GAME_PRICE = 1_000L

    /** 확정되지 않은 회차([draw]가 null)는 판정하지 않는다 (DATA-001). */
    fun judge(games: List<List<Int>>, draw: Draw?): TicketResult? {
        if (draw == null) return null
        val js = games.map { TicketJudge.judge(it, draw) }
        val byRank = js.filter { it.rank > 0 }.groupingBy { it.rank }.eachCount().toSortedMap()
        val prize = byRank.keys.associateWith { TicketJudge.prizeOf(it, draw) }
        return TicketResult(
            js,
            RankTally(
                byRank,
                byRank.entries.sumOf { (r, n) -> (prize[r] ?: 0L) * n },
                byRank.keys.filter { prize[it] == null },
            ),
        )
    }

    fun summary(round: Int, tickets: List<Ticket>, draws: Map<Int, Draw>): RoundSummary? {
        val mine = tickets.filter { it.round == round }
        if (mine.isEmpty()) return null
        val rs = mine.map { judge(it.games, draws[round]) }
        return RoundSummary(round, mine.size, if (rs.any { it == null }) null else rs.fold(RankTally.NONE) { a, r -> a + r!!.tally })
    }

    /**
     * 이미 저장한 용지인지. QR 용지는 회차·끝 번호·번호가 모두 같으면 같은 용지,
     * 한쪽이라도 직접 입력이면 끝 번호가 없으므로 회차와 번호만 비교한다.
     */
    fun isDuplicate(t: Ticket, saved: List<Ticket>): Boolean = saved.any { s ->
        s.round == t.round && sameGames(s.games, t.games) &&
            (t.source == TicketSource.MANUAL || s.source == TicketSource.MANUAL || s.serial == t.serial)
    }

    /** 최근 달이 앞. */
    fun monthly(tickets: List<Ticket>, draws: Map<Int, Draw>): List<MonthRecord> =
        tickets.groupBy { YearMonth.from(DrawSchedule.drawDate(it.round)) }
            .map { (m, ts) ->
                val games = ts.sumOf { it.games.size }
                val tally = ts.mapNotNull { judge(it.games, draws[it.round])?.tally }.fold(RankTally.NONE, RankTally::plus)
                MonthRecord(m, ts.sortedByDescending { it.round }, games, games * GAME_PRICE, tally)
            }
            .sortedByDescending { it.month }

    fun sameGames(a: List<List<Int>>, b: List<List<Int>>): Boolean =
        a.size == b.size && a.indices.all { a[it].sorted() == b[it].sorted() }
}
