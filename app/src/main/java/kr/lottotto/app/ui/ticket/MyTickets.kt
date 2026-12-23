package kr.lottotto.app.ui.ticket

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kr.lottotto.app.data.saved.SavedTicket
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.RankTally
import kr.lottotto.app.domain.TicketBook
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.Gap
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.kit.BallRow
import kr.lottotto.app.ui.kit.BallSize
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.FlatList
import kr.lottotto.app.ui.kit.GameLines
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.ListRow
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.Note
import kr.lottotto.app.ui.kit.RowDivider
import kr.lottotto.app.ui.kit.SecTitle
import kr.lottotto.app.ui.kit.StateBox
import kr.lottotto.app.ui.kit.StateKind
import kr.lottotto.app.ui.kit.TextBtn
import kr.lottotto.app.ui.kit.crowded
import kr.lottotto.app.ui.saved.EmptyVault
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc
import java.time.Instant
import java.time.YearMonth

/** 결과가 아직 없는 회차의 상태 문구: 추첨 전이면 `추첨 대기`, 추첨 뒤면 `결과 확인 중`. */
internal fun Env.waitText(round: Int): String = if (DrawSchedule.drawTime(round).toInstant().isAfter(now)) "추첨 대기" else "결과 확인 중"

/** 보관함 › 내 용지 (R7·R9). 추첨이 끝나면 다시 찍지 않아도 결과가 바뀌어 보인다. */
@Composable
fun TicketsTab(env: Env) {
    if (env.tickets.isEmpty()) {
        EmptyVault(Ic.TICKET, "저장한 용지가 없습니다", "복권을 산 뒤 QR을 한 번만 찍어 두세요.\n추첨이 끝나면 결과가 여기에 나옵니다.")
        return
    }
    val list = env.tickets.sortedWith(compareByDescending<SavedTicket> { it.round }.thenByDescending { it.savedAtEpochMs })
    val (done, wait) = list.partition { env.draws.has(it.round) }
    val m = TicketBook.monthly(env.tickets.map(SavedTicket::toTicket), env.draws.draws).first()
    FlatList {
        ListRow(
            "${m.month.monthValue}월 구매 ${Fmt.won(m.spent)}", onClick = env.vm::openRecords, leading = Ic.STATS,
            meta = wonLine(m.tally),
        )
    }
    if (wait.isNotEmpty()) {
        SecTitle("추첨 대기")
        FlatList { wait.forEachIndexed { i, t -> if (i > 0) RowDivider(); TicketRow(env, t) } }
    }
    if (done.isNotEmpty()) {
        SecTitle("지난 용지")
        FlatList { done.forEachIndexed { i, t -> if (i > 0) RowDivider(); TicketRow(env, t) } }
    }
}

/** 합계 금액: 낙첨뿐이면 0원, 자료가 없는 등수가 있으면 확인 중임을 함께 알린다 (R12). */
private fun prizeText(t: RankTally): String = Fmt.amount(t) ?: Fmt.won(0)

/** 월별 줄: `당첨 50,000원`. 금액을 하나도 모르면 `당첨금 확인 중`만 쓴다. */
private fun wonLine(t: RankTally): String = prizeText(t).let { if (it.startsWith("당첨금")) it else "당첨 $it" }

@Composable
private fun TicketRow(env: Env, t: SavedTicket) {
    val r = TicketBook.judge(t.games, env.draws.draws[t.round])
    val win = r?.tally?.won == true
    val stacked = crowded()
    val side: @Composable () -> Unit = {
        Column(horizontalAlignment = if (stacked) Alignment.Start else Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(r?.let { Fmt.ranksOnly(it.tally) } ?: env.waitText(t.round), style = LottoType.label, color = if (win) lc.success else lc.text3)
            if (win) {
                val claimed = t.claimedAtEpochMs != null
                Text(
                    if (claimed) "수령 완료" else "받기 전",
                    Modifier.clip(RoundedCornerShape(6.dp)).background(if (claimed) lc.surface2 else lc.warningSoft).padding(horizontal = 8.dp, vertical = 1.dp),
                    style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = if (claimed) lc.text2 else lc.warning,
                )
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button) { env.vm.openTicket(t.id) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("${t.round}회 · ${t.games.size}게임", style = LottoType.body.copy(fontWeight = FontWeight.Bold), color = lc.text)
            Meta("${Fmt.md(DrawSchedule.drawDate(t.round))} 추첨")
            if (stacked) side()
        }
        if (!stacked) side()
        LIcon(Ic.CHEV, tint = lc.text3)
    }
}

/** 저장한 용지 상세: 결과·당첨금 수령 표시·삭제 (R9·R10). */
@Composable
fun MyTicketScreen(env: Env, id: String) {
    val t = env.tickets.firstOrNull { it.id == id }
    if (t == null) {
        EmptyVault(Ic.TICKET, "지운 용지입니다", "보관함에서 다른 용지를 골라 주세요.")
        return
    }
    val draw = env.draws.draws[t.round]
    val r = TicketBook.judge(t.games, draw)
    val date = DrawSchedule.drawDate(t.round)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("${t.round}회 · ${Fmt.md(date)} 추첨", style = LottoType.title, color = lc.text)
        Meta("${t.games.size}게임 · ${Fmt.won(t.games.size * TicketBook.GAME_PRICE)} · ${Fmt.md(Instant.ofEpochMilli(t.savedAtEpochMs).atZone(DrawSchedule.ZONE).toLocalDate())} 저장")
    }
    if (draw == null || r == null) {
        val wait = env.waitText(t.round)
        StateBox(
            StateKind.INFO, Ic.CLOCK, wait,
            if (wait == "추첨 대기") "${Fmt.mdw(date)} 추첨이 끝나면 자동으로 결과가 나옵니다." else "결과가 확인되면 자동으로 나옵니다.",
        )
    } else {
        BallRow(draw.numbers, BallSize.MD, Modifier.fillMaxWidth(), bonus = draw.bonus, showBonusCap = false, label = "당첨번호 ", fill = true)
        Text(
            if (r.tally.won) Fmt.tally(r.tally) else "당첨된 게임이 없습니다",
            Modifier.padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = LottoType.title, color = if (r.tally.won) lc.success else lc.text,
        )
        if (r.tally.won) Claim(env, t, r.tally)
    }
    FlatList { GameLines(t.games, r?.judgements, rankOnly = true) }
    Gap(14)
    Note("최종 당첨 여부는 동행복권 공식 결과와 실물 복권으로 확인해 주세요. 당첨금은 실물 복권이 있어야 받을 수 있습니다.")
    Gap(14)
    LButton("용지 삭제", { env.vm.deleteTicket(t.id) }, Modifier.fillMaxWidth(), style = BtnStyle.DANGER_OUTLINE, icon = Ic.TRASH)
}

@Composable
private fun Claim(env: Env, t: SavedTicket, tally: RankTally) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(lc.surface).border(1.dp, lc.lineStrong, shape).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Meta("당첨금" + if ((tally.best ?: 5) <= 3) " (세금 빼기 전)" else "")
        Text(prizeText(tally), style = LottoType.h1, color = lc.text)
        val at = t.claimedAtEpochMs
        if (at != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LIcon(Ic.CHECK, tint = lc.success, size = 20.dp)
                Text("${Fmt.md(Instant.ofEpochMilli(at).atZone(DrawSchedule.ZONE).toLocalDate())} 수령 완료", Modifier.weight(1f), style = LottoType.label, color = lc.success)
                TextBtn("되돌리기", { env.vm.setClaimed(t.id, false) })
            }
        } else {
            Note("지급기한은 실물 복권 앞면에 적혀 있습니다.")
            Gap(6)
            LButton("당첨금 받았어요", { env.vm.setClaimed(t.id, true) }, Modifier.fillMaxWidth(), style = BtnStyle.PRIMARY, icon = Ic.CHECK, large = true)
        }
    }
    Gap(14)
}

/** 월별 구매·당첨 기록 (R11). 저장한 용지만 더한다. */
@Composable
fun RecordsScreen(env: Env) {
    val ms = TicketBook.monthly(env.tickets.map(SavedTicket::toTicket), env.draws.draws)
    if (ms.isEmpty()) {
        EmptyVault(Ic.STATS, "기록이 없습니다", "용지를 저장하면 월별 금액이 나옵니다.")
        return
    }
    val total = ms.fold(RankTally.NONE) { a, m -> a + m.tally }
    val stacked = crowded()
    if (stacked) {
        Total("전체 구매", Fmt.won(ms.sumOf { it.spent }))
        Gap(8)
        Total("전체 당첨", prizeText(total))
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Total("전체 구매", Fmt.won(ms.sumOf { it.spent }), Modifier.weight(1f))
            Total("전체 당첨", prizeText(total), Modifier.weight(1f))
        }
    }
    SecTitle("월별")
    FlatList {
        ms.forEachIndexed { i, m ->
            if (i > 0) RowDivider()
            val open = m.month in env.ui.openMonths
            val money: @Composable () -> Unit = {
                Column(horizontalAlignment = if (stacked) Alignment.Start else Alignment.End) {
                    Text("구매 ${Fmt.won(m.spent)}", style = LottoType.label, color = lc.text)
                    Text(wonLine(m.tally), style = LottoType.label, color = if (m.tally.won) lc.success else lc.text3)
                }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).semantics { stateDescription = if (open) "펼침" else "접힘" }
                    .clickable(role = Role.Button) { env.vm.toggleMonth(m.month) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${m.month.year}년 ${m.month.monthValue}월", style = LottoType.body.copy(fontWeight = FontWeight.Bold), color = lc.text)
                    Meta("용지 ${m.tickets.size}장 · ${m.games}게임")
                    if (stacked) money()
                }
                if (!stacked) money()
                LIcon(Ic.DOWN, tint = lc.text3)
            }
            if (open) {
                Column(Modifier.padding(start = 16.dp)) {
                    env.tickets.filter { YearMonth.from(DrawSchedule.drawDate(it.round)) == m.month }.sortedByDescending { it.round }.forEach {
                        RowDivider()
                        TicketRow(env, it)
                    }
                }
            }
        }
    }
    Gap(12)
    Meta("저장한 용지만 더한 금액입니다. 당첨금은 세금 빼기 전이며, 추첨한 달을 기준으로 나눕니다.")
}

@Composable
private fun Total(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 6.dp)) {
        Meta(label)
        Text(value, style = LottoType.h1, color = lc.text)
    }
}
