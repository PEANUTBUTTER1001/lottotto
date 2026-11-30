package kr.lottotto.app.ui.ticket

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.TicketJudge
import kr.lottotto.app.domain.TicketSource
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.Gap
import kr.lottotto.app.ui.Route
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.kit.BallRow
import kr.lottotto.app.ui.kit.BallSize
import kr.lottotto.app.ui.kit.BtnRow
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.FlatList
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.Note
import kr.lottotto.app.ui.kit.RowDivider
import kr.lottotto.app.ui.kit.StateBox
import kr.lottotto.app.ui.kit.StateKind
import kr.lottotto.app.ui.kit.flex
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc

/** 복권 확인 결과 (FR-005·FR-006). 미발표 회차는 판정하지 않는다 (DATA-001). 결과는 저장하지 않는다 (SEC-001). */
@Composable
fun TicketScreen(env: Env) {
    val t = env.ui.ticket ?: return
    val draw = env.draws.draws[t.round]
    val date = DrawSchedule.drawDate(t.round)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("${t.round}회 · ${Fmt.md(date)} 추첨", style = LottoType.title, color = lc.text)
        Meta("${if (t.source == TicketSource.QR) "QR로 읽음" else "직접 입력"} · ${t.games.size}게임")
        if (draw != null) {
            Gap(10)
            BallRow(draw.numbers, BallSize.MD, Modifier.fillMaxWidth(), bonus = draw.bonus, label = "당첨번호 ", fill = true)
        }
    }
    if (draw == null) {
        StateBox(StateKind.INFO, Ic.CLOCK, "${t.round}회 결과 확인 중", "${Fmt.mdw(date)} 추첨 결과가 확인되면 다시 확인해 주세요.")
        Gap(12)
        FlatList {
            t.games.forEachIndexed { i, g ->
                if (i > 0) RowDivider()
                GameRow(i) { BallRow(g, BallSize.SM, label = "${Fmt.GAME_LETTERS[i]}게임 ") }
            }
        }
        Foot(env)
        return
    }
    val js = t.games.map { TicketJudge.judge(it, draw) }
    val byRank = js.filter { it.rank > 0 }.groupingBy { it.rank }.eachCount().toSortedMap()
    val sumTxt = if (byRank.isEmpty()) "당첨된 게임이 없습니다" else byRank.entries.joinToString(" · ") { "${it.key}등 ${it.value}게임" }
    val prizes = byRank.keys.mapNotNull { k -> TicketJudge.FIXED_PRIZE[k]?.let { "${k}등 $it" } }.joinToString(" · ")
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(sumTxt, style = LottoType.title, color = lc.text)
        if (prizes.isNotEmpty()) Meta("게임당 당첨금 $prizes")
        if (byRank.keys.any { it <= 3 }) Meta("1~3등 당첨금은 동행복권 발표를 확인해 주세요.")
    }
    FlatList {
        t.games.forEachIndexed { i, g ->
            if (i > 0) RowDivider()
            val j = js[i]
            val win = j.rank > 0
            GameRow(i) {
                // 공을 남는 폭까지 키워 번호와 일치 여부 사이 빈 간격을 없앤다
                BallRow(g, BallSize.SM, Modifier.weight(1f), hits = j.hits, label = "${Fmt.GAME_LETTERS[i]}게임 ", fill = true)
                Column(horizontalAlignment = Alignment.End) {
                    Text("${j.matchCount}개 일치", style = LottoType.label, color = if (win) lc.success else lc.text)
                    Text(Fmt.rankLong(j), style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = if (win) lc.success else lc.text3, textAlign = TextAlign.End)
                }
            }
        }
    }
    Foot(env)
}

@Composable
private fun GameRow(i: Int, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(Fmt.GAME_LETTERS[i].toString(), Modifier.width(22.dp), style = LottoType.label.copy(fontWeight = FontWeight.ExtraBold), color = lc.text2)
        content()
    }
}

@Composable
private fun Foot(env: Env) {
    Gap(14)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LIcon(Ic.INFO, tint = lc.text2, size = 18.dp)
        Note("최종 당첨 여부는 동행복권 공식 결과와 실물 복권으로 확인해 주세요.")
    }
    Gap(18)
    BtnRow {
        LButton("다른 복권 확인", env.vm::openScan, flex(), style = BtnStyle.PRIMARY, icon = Ic.QR, large = true)
        LButton("홈으로", { env.vm.nav(Route.Home) }, flex(), large = true)
    }
}
