package kr.lottotto.app.ui.generate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import kr.lottotto.app.ui.theme.Dimens
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.foundation.selection.toggleable
import kr.lottotto.app.ui.kit.RowDivider
import androidx.compose.ui.draw.scale
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kr.lottotto.app.domain.ALL_NUMBERS
import kr.lottotto.app.domain.FrequencyCalculator
import kr.lottotto.app.domain.MAX_INCLUDE
import kr.lottotto.app.domain.PickMode
import kr.lottotto.app.domain.PickPlan
import kr.lottotto.app.domain.PickPlanner
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.Gap
import kr.lottotto.app.ui.PickTarget
import kr.lottotto.app.ui.StatsSort
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.kit.Ball
import kr.lottotto.app.ui.kit.BallRow
import kr.lottotto.app.ui.kit.BallSize
import kr.lottotto.app.ui.kit.BtnRow
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.FlatList
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.LSwitch
import kr.lottotto.app.ui.kit.ListRow
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.Note
import kr.lottotto.app.ui.kit.SlipMark
import kr.lottotto.app.ui.kit.SlipNumberGrid
import androidx.compose.foundation.layout.FlowRow
import kr.lottotto.app.domain.TicketBook
import kr.lottotto.app.ui.kit.SecTitle
import kr.lottotto.app.ui.kit.Seg
import kr.lottotto.app.ui.kit.SegOption
import kr.lottotto.app.ui.kit.StateBox
import kr.lottotto.app.ui.kit.StateKind
import kr.lottotto.app.ui.kit.TextBtn
import kr.lottotto.app.ui.kit.flex
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc

/** 번호 뽑기 결과 (FR-001). */
@Composable
fun GenerateScreen(env: Env) {
    val c = env.ui.current ?: return
    val vm = env.vm
    // 1게임은 번호 칸, 5게임은 게임 칸에 같은 내용이 있으면 `저장됨` (R2)
    val saved = if (c.games.size == 1) env.saved.any { it.numbers.sorted() == c.numbers } else env.bundles.any { TicketBook.sameGames(it.games, c.games) }
    // 화면 전용 배치(App.kt에서 공통 스크롤 밖): 번호는 남는 높이의 가운데, 버튼 4개는 아래 고정
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = Dimens.gutter, vertical = 12.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                // 기본(1~45 전체)은 안내 없이, 조건이 있을 때만 적용한 조건을 보여 준다
                Fmt.criteriaExtra(c.cond, c.candCount)?.let {
                    Text(it, Modifier.fillMaxWidth().padding(bottom = 18.dp), style = LottoType.meta, color = lc.text2, textAlign = TextAlign.Center)
                }
                if (c.games.size == 1) {
                    BallRow(c.numbers, BallSize.XL, Modifier.fillMaxWidth(), label = "뽑은 번호 ", animKey = env.ui.ballsAnimKey, center = true)
                } else {
                    // 5회 뽑기: A~E 게임을 한 줄씩
                    FlatList {
                        c.games.forEachIndexed { i, g ->
                            if (i > 0) RowDivider()
                            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(Fmt.GAME_LETTERS[i].toString(), Modifier.width(22.dp), style = LottoType.label.copy(fontWeight = FontWeight.ExtraBold), color = lc.text2)
                                BallRow(g, BallSize.LG, Modifier.weight(1f), label = "${Fmt.GAME_LETTERS[i]}게임 ", animKey = env.ui.ballsAnimKey, fill = true)
                            }
                        }
                    }
                }
                if (c.cond.mode != PickMode.RANDOM) {
                    val f = vm.freq(env.draws)
                    Gap(24)
                    FlatList {
                        ListRow("출현 횟수 보기", onClick = { vm.openStats(fromCond = false) }, leading = Ic.STATS, meta = f?.let { "${it.from}~${it.to}회 · 50회" })
                    }
                    Gap(10)
                    Note(Fmt.PROBABILITY_NOTE)
                }
            }
        }
        HorizontalDivider(color = lc.line)
        // 1줄: 공유하기 | 저장하기, 2줄: 조건 설정 | 다시 뽑기
        Column(Modifier.fillMaxWidth().background(lc.bg).padding(horizontal = Dimens.gutter, vertical = 10.dp)) {
            // 왼쪽: 뽑지 않고 직접 고르기 (R4). 오른쪽: 체크하면 한 번에 5게임, 끄면 1게임
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.Center) {
            TextBtn("번호 직접 저장", vm::openManualSave, Modifier.align(Alignment.CenterVertically), icon = Ic.PENCIL)
            Row(
                Modifier.align(Alignment.CenterVertically).heightIn(min = 48.dp)
                    .toggleable(value = env.ui.fiveGames, role = Role.Checkbox, onValueChange = { vm.toggleFiveGames() })
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = env.ui.fiveGames,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(checkedColor = lc.primary, uncheckedColor = lc.lineStrong, checkmarkColor = lc.onPrimary),
                    // 기본 체크박스(20dp)를 1.3배로 키워 누르기 쉽게
                    modifier = Modifier.padding(12.dp).scale(1.3f),
                )
                Text("5회 뽑기", style = LottoType.title, color = lc.text)
            }
            }
            Gap(4)
            BtnRow {
                LButton("공유하기", { vm.sharePick(c.games) }, flex(), style = BtnStyle.TONAL, icon = Ic.CHAT, large = true)
                LButton(if (saved) "저장됨" else "저장하기", { vm.saveCurrent() }, flex(), style = BtnStyle.PRIMARY, icon = if (saved) Ic.CHECK else Ic.BOOKMARK, large = true, enabled = !saved)
            }
            Gap(8)
            BtnRow {
                // 윗줄과 같은 높이(58dp)
                LButton("조건 설정", { vm.openCond() }, flex(), icon = Ic.TUNE, large = true)
                LButton("다시 뽑기", { vm.regen() }, flex(), icon = Ic.REFRESH, large = true)
            }
        }
    }
}

/**
 * 조건 바꿔 뽑기 시트 본문 (FR-002). 판단 순서대로 1 어디서 → 2 홀짝 → 3 번호 직접 정하기.
 * 뽑기 버튼·조건 요약·막힌 이유는 [CondFooter]가 화면 아래에 고정해서 보여 준다.
 */
@Composable
fun CondSheet(env: Env) {
    val vm = env.vm
    val c = env.ui.cond
    val f = vm.freq(env.draws) ?: FrequencyCalculator.compute(emptyMap(), 0, 0)
    val held = env.draws.latest == null || f.held
    val hotN = if (held) 0 else FrequencyCalculator.candidates(PickMode.HOT, f).size
    val coldN = if (held) 0 else FrequencyCalculator.candidates(PickMode.COLD, f).size

    // 1 어디서 뽑을까요?
    StepTitle(1, "어디서 뽑을까요?", top = 4.dp)
    val modes = listOf(
        Triple(PickMode.RANDOM, "무작위", "1~45 전체에서 뽑습니다."),
        Triple(PickMode.HOT, "많이 나온 숫자", if (held) "지금은 쓸 수 없습니다." else "최근 50회에 많이 나온 ${hotN}개에서 뽑습니다."),
        Triple(PickMode.COLD, "적게 나온 숫자", if (held) "지금은 쓸 수 없습니다." else "최근 50회에 적게 나온 ${coldN}개에서 뽑습니다."),
    )
    modes.forEach { (m, t, d) ->
        RadioRow(t, d, selected = c.mode == m, enabled = m == PickMode.RANDOM || !held) { vm.condMode(m) }
    }
    if (env.draws.latest != null && f.held) {
        StateBox(StateKind.WARN, Ic.ALERT, "${f.missing.joinToString(", ")}회 결과 확인 중", "확인이 끝나면 다시 쓸 수 있습니다. 무작위 뽑기는 그대로 됩니다.")
    }
    // 출현 횟수는 많이·적게를 골랐을 때만, 그 선택 바로 아래에서 확인
    if (c.mode != PickMode.RANDOM && !held) {
        TextBtn("후보 ${if (c.mode == PickMode.HOT) hotN else coldN}개 출현 횟수 보기", { vm.openStats(fromCond = true) }, icon = Ic.STATS, color = lc.primary)
        Note(Fmt.PROBABILITY_NOTE, Modifier.padding(start = 4.dp, top = 2.dp))
    }

    // 2 홀짝
    StepTitle(2, "홀짝 맞추기")
    FlatList {
        ListRow("홀짝 3개씩", meta = "홀수 3개, 짝수 3개로 맞춥니다.", chevron = false, trailing = { LSwitch(c.oddEven, vm::toggleOddEven, "홀짝 3개씩") })
    }

    // 3 번호 직접 정하기 — 모드 전환과 개수를 용지 머리에 붙여 숫자를 누르는 곳에서 항상 보이게 한다
    StepTitle(3, "번호 직접 정하기 (선택)")
    val target = env.ui.pickTarget
    SlipNumberGrid(
        markOf = { n -> if (n in c.include) SlipMark.INCLUDE else if (n in c.exclude) SlipMark.EXCLUDE else SlipMark.NONE },
        onToggle = vm::toggleNum,
        hint = if (target == PickTarget.INCLUDE) "꼭 넣을 숫자를 고르는 중" else "뺄 숫자를 고르는 중",
        header = {
            Seg(
                listOf(
                    SegOption(PickTarget.INCLUDE, "꼭 넣기 ${c.include.size}/$MAX_INCLUDE"),
                    SegOption(PickTarget.EXCLUDE, "빼기 ${c.exclude.size}"),
                ),
                target, vm::pickTarget, Modifier.fillMaxWidth(),
            )
        },
    )
    if (c.include.isNotEmpty() || c.exclude.isNotEmpty()) TextBtn("넣기·빼기 모두 지우기", vm::clearPicks)
    Gap(8)
}

/**
 * 조건 시트 하단 고정 영역: 한도 안내 → 현재 조건 요약 또는 막힌 이유와 수정 버튼 → 뽑기 버튼.
 * 시트를 열자마자, 큰 글씨에서도 무엇을 누르면 끝나는지와 왜 막혔는지가 보인다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CondFooter(env: Env) {
    val vm = env.vm
    val c = env.ui.cond
    val f = vm.freq(env.draws) ?: FrequencyCalculator.compute(emptyMap(), 0, 0)
    val plan = PickPlanner.plan(c, f)
    Column(
        Modifier.fillMaxWidth().background(lc.surface).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        env.ui.condMsg?.let { InlineMsg(it) }
        if (plan is PickPlan.Blocked) {
            Column(
                Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(lc.dangerSoft).padding(12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LIcon(Ic.ALERT, tint = lc.danger, size = 20.dp)
                    Text(Fmt.cause(plan.cause), style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = lc.danger)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    plan.fixes.forEach { fx -> LButton(Fmt.fix(fx), { vm.condFix(fx) }, small = true) }
                }
            }
        } else {
            Text("선택한 조건  " + Fmt.criteriaShort(c), style = LottoType.meta.copy(fontWeight = FontWeight.SemiBold), color = lc.text2)
        }
        LButton("이 조건으로 뽑기", vm::condGenerate, Modifier.fillMaxWidth(), style = BtnStyle.PRIMARY, icon = Ic.DICE, large = true, enabled = plan is PickPlan.Ready)
    }
}

@Composable
private fun StepTitle(step: Int, text: String, top: androidx.compose.ui.unit.Dp = 22.dp) {
    Row(Modifier.padding(top = top, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // 글씨를 키우면 번호 동그라미도 함께 커지도록 최소 크기만 지정
        Box(
            Modifier.heightIn(min = 24.dp).widthIn(min = 24.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(lc.primarySoft).padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("$step", style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = lc.onPrimarySoft)
        }
        Text(text, Modifier.semantics { heading() }, style = LottoType.label, color = lc.text)
    }
}

/** 최근 50회 출현 횟수 시트 (FR-003). */
@Composable
fun StatsSheet(env: Env, mode: PickMode) {
    val f = env.vm.freq(env.draws) ?: return
    val cands = if (mode == PickMode.RANDOM || f.held) null else FrequencyCalculator.candidates(mode, f).toSet()
    val max = (1..45).maxOf { f.counts[it] }.coerceAtLeast(1)
    Meta("${f.from}~${f.to}회 · 본번호 6개 기준 · 보너스 제외" + (cands?.let { "\n${Fmt.modeName(mode)} 후보 ${it.size}개를 진하게 표시했습니다." } ?: ""))
    Gap(10)
    Seg(listOf(SegOption(StatsSort.NUM, "번호순"), SegOption(StatsSort.COUNT, "많은 순")), env.ui.statsSort, env.vm::statsSort, Modifier.fillMaxWidth())
    Gap(8)
    val rows = if (env.ui.statsSort == StatsSort.COUNT) ALL_NUMBERS.sortedWith(compareBy({ -f.counts[it] }, { it })) else ALL_NUMBERS
    rows.forEach { n ->
        val cnt = f.counts[n]
        val on = cands?.contains(n) == true
        Row(
            Modifier.fillMaxWidth().padding(vertical = 3.dp).clearAndSetSemantics { contentDescription = "${n}번 ${cnt}회" + if (on) ", 후보" else "" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Ball(n, BallSize.XS)
            Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(lc.surface2)) {
                Box(Modifier.fillMaxWidth(cnt / max.toFloat()).height(12.dp).clip(RoundedCornerShape(6.dp)).background(if (on) lc.primary else lc.lineStrong))
            }
            Text("${cnt}회" + if (on) " · 후보" else "", Modifier.width(86.dp), style = LottoType.meta.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), color = if (on) lc.text else lc.text2, textAlign = TextAlign.End)
        }
    }
}

@Composable
fun RadioRow(title: String, desc: String?, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .androidx_selectable(selected, enabled, onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.padding(4.dp).width(22.dp).height(22.dp).clip(RoundedCornerShape(11.dp))
                .background(if (selected) lc.primary else lc.lineStrong),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(if (selected) 8.dp else 16.dp).height(if (selected) 8.dp else 16.dp).clip(RoundedCornerShape(8.dp)).background(if (selected) lc.onPrimary else lc.surface))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = LottoType.body.copy(fontWeight = FontWeight.Bold), color = if (enabled) lc.text else lc.text3)
            if (desc != null) Text(desc, style = LottoType.meta, color = lc.text3)
        }
    }
}

private fun Modifier.androidx_selectable(selected: Boolean, enabled: Boolean, onClick: () -> Unit): Modifier =
    this.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)

@Composable
fun InlineMsg(text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LIcon(Ic.INFO, tint = lc.warning, size = 20.dp)
        Text(text, style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = lc.warning)
    }
}
