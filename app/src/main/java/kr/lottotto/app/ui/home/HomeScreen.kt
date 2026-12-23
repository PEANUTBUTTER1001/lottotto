package kr.lottotto.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.DrawStatus
import kr.lottotto.app.domain.Prize
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.Gap
import kr.lottotto.app.ui.Route
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.kit.BallRow
import kr.lottotto.app.ui.kit.BallSize
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.FlatList
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.ListRow
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.RowDivider
import kr.lottotto.app.ui.kit.SecTitle
import kr.lottotto.app.ui.kit.StateBox
import kr.lottotto.app.ui.kit.StateKind
import kr.lottotto.app.ui.kit.flex
import kr.lottotto.app.ui.theme.Dimens
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc

@Composable
fun HomeScreen(env: Env) {
    val vm = env.vm
    val next = DrawSchedule.nextRound(env.now)
    // 이번 회차 당첨번호를 홈 맨 위에 당첨번호 탭과 같은 모양으로 둔다 (다음 추첨 안내는 바로 아래).
    DrawSummary(env, showSaleLeft = true)
    Text(
        "다음 추첨 ${next}회 · ${Fmt.mdw(DrawSchedule.drawDate(next))}",
        Modifier.padding(top = 12.dp, bottom = 12.dp),
        style = LottoType.meta,
        color = lc.text2,
    )
    // 번호 뽑기(FR-001)는 하단 탭 바로 위에 고정 (App.kt). 저장한 번호는 하단 탭으로 연다.
}

/** 홈·당첨번호 공통 최신 회차 요약 (두 화면이 같은 모양). 미확정이면 `지난 회차 당첨번호`로 전환 (AC-007). */
@Composable
fun DrawSummary(env: Env, showSaleLeft: Boolean = false) {
    val st = env.status
    val d = env.draws
    if (st == DrawStatus.Initial) {
        Column(Modifier.semantics { contentDescription = "당첨번호를 불러오는 중" }) {
            Box(Modifier.fillMaxWidth(0.6f).height(22.dp).clip(RoundedCornerShape(6.dp)).background(lc.surface2))
            Gap(10)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { repeat(6) { Box(Modifier.size(40.dp).clip(CircleShape).background(lc.surface2)) } }
        }
        return
    }
    val latest = d.latest
    val w = latest?.let { d.draws[it] }
    if (st is DrawStatus.Checking) {
        val body = "${Fmt.md(DrawSchedule.drawDate(st.round))} 추첨 결과를 확인하고 있습니다." +
            // 자동 조회 5회를 다 쓰면 수동 확인을 안내한다
            if (env.ui.autoRefreshPaused) "\n자동 확인을 멈췄습니다. 잠시 후 '새로 확인'을 눌러 주세요." else ""
        StateBox(StateKind.INFO, null, "${st.round}회 결과 확인 중", body)
    }
    if (st is DrawStatus.Error) {
        StateBox(StateKind.ERR, Ic.ALERT, "최신 결과를 불러오지 못했습니다", st.message + (d.lastChecked?.let { "\n마지막 확인 ${Fmt.mdt(it)}" } ?: "")) {
            LButton(if (d.refreshing) "확인 중" else "다시 시도", { env.vm.refresh() }, icon = Ic.REFRESH, small = true, busy = d.refreshing, enabled = env.online && env.vm.canRefreshRemote)
        }
    }
    if (w == null) return
    val label = if (st == DrawStatus.Ok) "이번 회차 당첨번호" else "지난 회차 당첨번호"
    DrawHero(env, w.round, label, if (st == DrawStatus.Ok) "결과 보내기" else "${w.round}회 결과 보내기", showSaleLeft)
}

/** 다음 회차 구매 마감(토요일 오후 8시)까지 남은 시간. 홈에서만 보인다. */
private const val SALE_LABEL = "구매 남은 시간"

@Composable
private fun SaleLeft(left: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(SALE_LABEL, style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = lc.text3)
        // 왼쪽 회차 글자와 가운데를 맞춘다
        Text(left, style = LottoType.title.copy(lineHeight = LottoType.hero.lineHeight), color = lc.text)
    }
}

/** 큰 회차 표시 (당첨번호·회차 상세). */
@Composable
fun DrawHero(env: Env, round: Int, label: String?, shareLabel: String, showSaleLeft: Boolean = false) {
    val w = env.draws.draws[round] ?: return
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val labelStyle = LottoType.meta.copy(fontWeight = FontWeight.Bold)
        val left = if (showSaleLeft) Fmt.saleLeft(DrawSchedule.saleRemaining(env.now)) else null
        val measurer = rememberTextMeasurer()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            fun wide(t: String, s: TextStyle) = measurer.measure(t, s).size.width
            // 좁은 화면·큰 글씨에서 나란히 들어가지 않으면 남은 시간을 추첨일 아래로 내린다
            val beside = left != null && maxOf(wide(label.orEmpty(), labelStyle), wide("${round}회", LottoType.hero)) +
                with(LocalDensity.current) { 12.dp.roundToPx() } + maxOf(wide(SALE_LABEL, labelStyle), wide(left, LottoType.title)) <= constraints.maxWidth
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        if (label != null) Text(label, style = labelStyle, color = lc.text3)
                        Text("${round}회", style = LottoType.hero, color = lc.text)
                    }
                    if (left != null && beside) SaleLeft(left)
                }
                Text("${Fmt.date(w.drawDate)} 추첨", style = LottoType.body, color = lc.text2)
                if (left != null && !beside) SaleLeft(left, Modifier.padding(top = 8.dp))
            }
        }
        Gap(14)
        BallRow(w.numbers, BallSize.LG, bonus = w.bonus, bonusCapGap = 5, label = "${round}회 당첨번호 ")
        Gap(16)
        kr.lottotto.app.ui.kit.BtnRow {
            LButton(shareLabel, { env.vm.shareDraw(round) }, flex(), style = BtnStyle.TONAL, icon = Ic.CHAT)
            // 홈·당첨번호·회차 상세 공통: 종이 복권 당첨 확인(QR·직접 입력)
            LButton("당첨 확인", { env.vm.openScan() }, flex(), icon = Ic.QR)
        }
        w.prize?.let { PrizeTable(it) }
    }
}

/**
 * 등위별 당첨 결과 (공식 당첨결과 표).
 * 줄 맞춤을 표 전체에서 통일한다: 모든 등위가 한 줄(등위·기준 | 금액)에 들어가면 한 줄,
 * 하나라도 넘치면(좁은 화면·큰 글씨) 모든 등위를 두 줄(등위·기준 / 금액·게임 수)로 왼쪽 정렬한다.
 * 공식 자료에 없는 값(초기 회차 총 당첨금, 262회 이전 1등 자동·수동 구분)은 표시하지 않는다.
 */
@Composable
fun PrizeTable(p: Prize) {
    val rankStyle = LottoType.body.copy(fontWeight = FontWeight.Bold)
    val amountStyle = LottoType.body.copy(fontWeight = FontWeight.Bold)
    val metaStyle = LottoType.meta
    val rows = p.ranks.mapIndexed { i, r ->
        val amount = if (r.winners == 0L) "당첨 없음" else Fmt.won(r.perGame)
        val sub = if (r.winners == 0L) null else "${Fmt.num(r.winners)}게임" + if (r.total > 0) " · 총 ${Fmt.won(r.total)}" else ""
        PrizeLine("${r.rank}등", Prize.CRITERIA[i], amount, sub, r.winners == 0L)
    }
    val measurer = rememberTextMeasurer()
    SecTitle("당첨 결과")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gapPx = with(LocalDensity.current) { 12.dp.toPx() }
        val maxPx = constraints.maxWidth.toFloat()
        val inline = rows.all { l ->
            val lead = maxOf(measurer.measure(l.rank, rankStyle).size.width, measurer.measure(l.criteria, metaStyle).size.width)
            val ctl = maxOf(measurer.measure(l.amount, amountStyle).size.width, l.sub?.let { measurer.measure(it, metaStyle).size.width } ?: 0)
            lead + gapPx + ctl <= maxPx
        }
        FlatList {
            rows.forEachIndexed { i, l ->
                if (i > 0) RowDivider()
                val lead: @Composable () -> Unit = {
                    if (inline) {
                        Column {
                            Text(l.rank, style = rankStyle, color = lc.text)
                            Text(l.criteria, style = metaStyle, color = lc.text3)
                        }
                    } else {
                        Text("${l.rank} · ${l.criteria}", style = rankStyle, color = lc.text)
                    }
                }
                val amount: @Composable () -> Unit = {
                    Column(horizontalAlignment = if (inline) Alignment.End else Alignment.Start) {
                        Text(l.amount, style = if (l.none) LottoType.body else amountStyle, color = if (l.none) lc.text3 else lc.text)
                        if (l.sub != null) Text(l.sub, style = metaStyle, color = lc.text3)
                    }
                }
                if (inline) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { lead() }
                        amount()
                    }
                } else {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        lead()
                        amount()
                    }
                }
            }
        }
    }
    if (p.firstByKnown) {
        Gap(8)
        Meta("1등 ${p.ranks[0].winners}게임 · 자동 ${p.firstAuto} · 수동 ${p.firstManual} · 반자동 ${p.firstSemi}")
    }
}

private data class PrizeLine(val rank: String, val criteria: String, val amount: String, val sub: String?, val none: Boolean)
