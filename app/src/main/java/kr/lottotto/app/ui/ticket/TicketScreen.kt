package kr.lottotto.app.ui.ticket

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kr.lottotto.app.data.saved.SavedTicket
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.TicketBook
import kr.lottotto.app.domain.TicketJudge
import kr.lottotto.app.domain.TicketSource
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.Gap
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.kit.BallRow
import kr.lottotto.app.ui.kit.BallSize
import kr.lottotto.app.ui.kit.BtnRow
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.FlatList
import kr.lottotto.app.ui.kit.GameLines
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.Note
import kr.lottotto.app.ui.kit.StateBox
import kr.lottotto.app.ui.kit.StateKind
import kr.lottotto.app.ui.kit.flex
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc

/**
 * 복권 확인 결과 (FR-005·FR-006). 미발표 회차는 판정하지 않는다 (DATA-001).
 * `이 용지 저장`을 누른 경우에만 저장한다 (R8·SEC-001).
 */
@Composable
fun TicketScreen(env: Env) {
    val t = env.ui.ticket ?: return
    val draw = env.draws.draws[t.round]
    val r = TicketBook.judge(t.games, draw)
    val date = DrawSchedule.drawDate(t.round)
    val saved = TicketBook.isDuplicate(t, env.tickets.map(SavedTicket::toTicket))
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("${t.round}회 · ${Fmt.md(date)} 추첨", style = LottoType.title, color = lc.text)
        Meta("${if (t.source == TicketSource.QR) "QR로 읽음" else "직접 입력"} · ${t.games.size}게임")
        if (draw != null) {
            Gap(10)
            BallRow(draw.numbers, BallSize.MD, Modifier.fillMaxWidth(), bonus = draw.bonus, label = "당첨번호 ", fill = true)
        }
    }
    if (draw == null || r == null) {
        StateBox(
            StateKind.INFO, Ic.CLOCK,
            if (env.waitText(t.round) == "추첨 대기") "아직 추첨 전입니다" else "${t.round}회 결과 확인 중",
            if (saved) "저장한 용지입니다. 결과가 나오면 자동으로 확인합니다." else "용지를 저장해 두면 다시 찍지 않아도 결과가 나옵니다.",
        )
        Gap(8)
    } else {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(if (r.tally.won) Fmt.tally(r.tally) else "당첨된 게임이 없습니다", style = LottoType.title, color = lc.text)
            if (r.tally.won) {
                Meta("1게임당 " + r.tally.byRank.keys.joinToString(" · ") { k -> "${k}등 " + (TicketJudge.prizeOf(k, draw)?.let(Fmt::won) ?: "당첨금 확인 중") })
            }
        }
    }
    FlatList { GameLines(t.games, r?.judgements, rankOnly = false) }
    Gap(14)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LIcon(Ic.INFO, tint = lc.text2, size = 18.dp)
        Note("최종 당첨 여부는 동행복권 공식 결과와 실물 복권으로 확인해 주세요.")
    }
    Gap(18)
    // 결과를 기다리는 용지는 저장이, 결과가 나온 용지는 다음 복권 확인이 먼저다
    BtnRow {
        LButton(
            if (saved) "저장됨" else "이 용지 저장", env.vm::saveChecked, flex(),
            style = if (r == null) BtnStyle.PRIMARY else BtnStyle.OUTLINE, icon = if (saved) Ic.CHECK else Ic.TICKET, large = true, enabled = !saved,
        )
        LButton("다른 복권 확인", { env.vm.openScan() }, flex(), style = if (r == null) BtnStyle.OUTLINE else BtnStyle.PRIMARY, icon = Ic.QR, large = true)
    }
}
