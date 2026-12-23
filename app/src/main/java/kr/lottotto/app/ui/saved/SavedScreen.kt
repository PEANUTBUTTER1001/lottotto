package kr.lottotto.app.ui.saved

import kr.lottotto.app.ui.ticket.TicketsTab
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import kr.lottotto.app.domain.ItemName
import kr.lottotto.app.domain.PickCondition
import kr.lottotto.app.domain.TicketBook
import kr.lottotto.app.ui.VaultTab
import kr.lottotto.app.ui.kit.GameLines
import kr.lottotto.app.ui.generate.InlineMsg
import kr.lottotto.app.ui.kit.RankOnly
import kr.lottotto.app.ui.kit.Seg
import kr.lottotto.app.ui.kit.SegOption
import kr.lottotto.app.ui.kit.crowded
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kr.lottotto.app.data.saved.SavedPick
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.Judgement
import kr.lottotto.app.domain.TicketJudge
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.Gap
import kr.lottotto.app.ui.RoundPickKind
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.kit.BallRow
import kr.lottotto.app.ui.kit.BallSize
import kr.lottotto.app.ui.kit.BtnRow
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.FlatList
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.IconBtn
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.ListRow
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.RowDivider
import kr.lottotto.app.ui.kit.SlipMark
import kr.lottotto.app.ui.kit.SlipNumberGrid
import kr.lottotto.app.ui.kit.TextBtn
import kr.lottotto.app.ui.kit.flex
import kr.lottotto.app.ui.generate.RadioRow
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc
import java.time.Instant

private fun Env.compareRound(): Int = ui.compareRound ?: draws.latest ?: DrawSchedule.nextRound(now)

/** 저장한 번호와 회차 비교 (FR-004). 확정되지 않은 회차는 판정하지 않는다. */
private fun Env.judgeSaved(s: SavedPick): Judgement? = TicketJudge.judgeOrNull(s.numbers, compareRound(), draws.draws)

private fun mdt(ms: Long) = Fmt.mdt(Instant.ofEpochMilli(ms))
private fun kindOf(manual: Boolean, c: PickCondition) = if (manual) "직접 고른 번호" else Fmt.criteriaShort(c)

/** 보관함 (FR-004·FR-012): 번호 · 게임 · 내 용지. */
@Composable
fun SavedScreen(env: Env) {
    fun n(x: Int) = if (x > 0) " $x" else ""
    Seg(
        listOf(
            SegOption(VaultTab.PICKS, "번호${n(env.saved.size)}"),
            SegOption(VaultTab.GAMES, "게임${n(env.bundles.size)}"),
            SegOption(VaultTab.TICKETS, "내 용지${n(env.tickets.size)}"),
        ),
        env.ui.vaultTab, env.vm::vaultTab, Modifier.fillMaxWidth(),
    )
    Gap(12)
    when (env.ui.vaultTab) {
        VaultTab.PICKS -> PicksTab(env)
        VaultTab.GAMES -> GamesTab(env)
        VaultTab.TICKETS -> TicketsTab(env)
    }
}

@Composable
internal fun EmptyVault(icon: Ic, title: String, body: String, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LIcon(icon, tint = lc.text3, size = 40.dp)
        Text(title, style = LottoType.title, color = lc.text, textAlign = TextAlign.Center)
        Text(body, style = LottoType.body, color = lc.text2, textAlign = TextAlign.Center)
        if (action != null) {
            Gap(8)
            action()
        }
    }
}

/** 비교할 회차 선택 + 당첨번호 + 요약 (번호·게임 공통). [bests]는 항목별 가장 높은 등수, 낙첨이면 null. */
@Composable
private fun CompareHead(env: Env, bests: List<Int?>, unit: String) {
    val r = env.compareRound()
    val d = env.draws.draws[r]
    val won = bests.filterNotNull()
    val sum = when {
        d == null && DrawSchedule.drawTime(r).toInstant().isAfter(env.now) -> "${r}회 추첨 전입니다. ${Fmt.md(DrawSchedule.drawDate(r))} 추첨 후 비교할 수 있습니다."
        d == null -> "${r}회 결과를 확인하고 있습니다. 확인되면 비교할 수 있습니다."
        won.isNotEmpty() -> "${bests.size}$unit 중 ${won.size}$unit 당첨 · 가장 높은 등수 ${won.min()}등"
        else -> "${bests.size}$unit 모두 낙첨"
    }
    // 비교 회차 선택·당첨번호를 화면 폭에 맞춰 채운다 (공은 폭에 맞춰 크기 조정, 최대 LG)
    val stacked = crowded()
    if (stacked) Meta("비교할 회차", Modifier.padding(bottom = 4.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!stacked) Meta("비교할 회차")
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, lc.lineStrong, RoundedCornerShape(10.dp))
                .clickable(role = Role.DropdownList) { env.vm.openRoundPick(RoundPickKind.COMPARE) }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("${r}회 · ${Fmt.md(DrawSchedule.drawDate(r))}", Modifier.weight(1f), style = LottoType.label, color = lc.text)
            LIcon(Ic.DOWN, size = 20.dp)
        }
    }
    if (d != null) {
        Gap(10)
        BallRow(d.numbers, BallSize.LG, Modifier.fillMaxWidth(), bonus = d.bonus, showBonusCap = false, label = "${r}회 당첨번호 ", fill = true)
    }
    Text(sum, Modifier.padding(top = 10.dp, bottom = 12.dp), style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = lc.text)
}

@Composable
private fun PicksTab(env: Env) {
    val vm = env.vm
    val list = env.saved
    if (list.isEmpty()) {
        EmptyVault(Ic.BOOKMARK, "저장한 번호가 없습니다", "번호를 뽑아 저장하거나, 아래에서 원하는 숫자를 직접 골라 저장하세요.") {
            LButton("번호 뽑기", vm::quickPick, style = BtnStyle.PRIMARY, icon = Ic.DICE, large = true)
        }
        return
    }
    val js = list.map { env.judgeSaved(it) }
    val stacked = crowded()
    CompareHead(env, js.map { j -> j?.rank?.takeIf { it > 0 } }, "개")
    FlatList {
        list.forEachIndexed { i, s ->
            if (i > 0) RowDivider()
            val j = js[i]
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f).clickable(role = Role.Button) { vm.savedDetail(s.id) }.padding(vertical = 10.dp)
                        .clearAndSetSemantics {
                            contentDescription = (s.name?.let { "$it, " } ?: "") + "${mdt(s.savedAtEpochMs)} 저장, ${s.numbers.joinToString(", ")}" +
                                (j?.let { ", ${it.matchCount}개 일치, ${Fmt.rankLong(it)}" } ?: ", 발표 전")
                        },
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (s.name != null) Text(s.name, style = LottoType.label, color = lc.text)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BallRow(s.numbers, BallSize.SM, Modifier.weight(1f), hits = j?.hits)
                        if (!stacked) RankOnly(j)
                    }
                    if (stacked) RankOnly(j)
                    Meta("${mdt(s.savedAtEpochMs)} · ${kindOf(s.manual, s.condition)}")
                }
                IconBtn(Ic.MORE, "${s.name ?: mdt(s.savedAtEpochMs)} 번호 메뉴", { vm.savedMenu(s.id) })
            }
        }
    }
    Gap(12)
    Meta("이 앱에서 뽑거나 직접 골라 저장한 번호입니다. 구매한 복권과 다릅니다.")
}

/** 게임: 최대 5게임을 통째로 한 묶음으로 (R2·R3). */
@Composable
private fun GamesTab(env: Env) {
    val vm = env.vm
    val list = env.bundles
    if (list.isEmpty()) {
        EmptyVault(Ic.BOOKMARK, "저장한 게임이 없습니다", "5회 뽑기로 뽑아 저장하거나, 아래에서 A~E게임을 직접 골라 통째로 저장하세요.") {
            LButton("5게임 뽑기", vm::quickFive, style = BtnStyle.PRIMARY, icon = Ic.DICE, large = true)
        }
        return
    }
    val draw = env.draws.draws[env.compareRound()]
    val rs = list.map { TicketBook.judge(it.games, draw) }
    CompareHead(env, rs.map { it?.tally?.best }, "묶음")
    list.forEachIndexed { i, b ->
        val r = rs[i]
        HorizontalDivider(color = lc.lineStrong)
        Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (b.name != null) Text(b.name, style = LottoType.title, color = lc.text)
                    val style = if (b.name != null) LottoType.label else LottoType.title
                    FlowRow {
                        Text("${b.games.size}게임 · ", style = style, color = lc.text)
                        Text(r?.let { Fmt.ranksOnly(it.tally) } ?: "발표 전", style = style, color = if (r?.tally?.won == true) lc.success else lc.text)
                    }
                    Meta("${mdt(b.savedAtEpochMs)} · ${kindOf(b.manual, b.condition)}")
                }
                IconBtn(Ic.MORE, "${b.name ?: mdt(b.savedAtEpochMs)} 게임 메뉴", { vm.bundleMenu(b.id) })
            }
            GameLines(b.games, r?.judgements, rankOnly = true, rowPadding = 6.dp, dividers = false)
        }
    }
    HorizontalDivider(color = lc.lineStrong)
    Gap(12)
    Meta("이 앱에서 뽑거나 직접 골라 저장한 게임입니다. 구매한 복권과 다릅니다.")
}

@Composable
fun SavedActionsSheet(env: Env, id: String) {
    val s = env.saved.firstOrNull { it.id == id } ?: return
    BallRow(s.numbers, BallSize.MD, Modifier.fillMaxWidth().padding(bottom = 10.dp), fill = true)
    ActionList(s.name, { env.vm.openName(VaultTab.PICKS, id) }, { env.vm.sharePick(listOf(s.numbers)) }, { env.vm.deleteSaved(id) })
}

@Composable
fun BundleActionsSheet(env: Env, id: String) {
    val b = env.bundles.firstOrNull { it.id == id } ?: return
    GameLines(b.games, null, rankOnly = true, rowPadding = 6.dp, dividers = false)
    Gap(10)
    ActionList(b.name, { env.vm.openName(VaultTab.GAMES, id) }, { env.vm.sharePick(b.games) }, { env.vm.deleteBundle(id) })
}

@Composable
private fun ActionList(name: String?, onName: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit) {
    FlatList {
        ListRow(if (name != null) "이름 바꾸기" else "이름 정하기", onClick = onName, leading = Ic.PENCIL, chevron = false)
        RowDivider()
        ListRow("공유하기", onClick = onShare, leading = Ic.CHAT, chevron = false)
        RowDivider()
        ListRow("삭제", onClick = onDelete, leading = Ic.TRASH, chevron = false, titleColor = lc.danger)
    }
}

/** 번호·게임 이름 정하기 (R5). 비워 두고 저장하면 이름을 지운다. */
@Composable
fun NameSheet(env: Env, tab: VaultTab, id: String) {
    val pick = if (tab == VaultTab.PICKS) env.saved.firstOrNull { it.id == id } else null
    val bundle = if (tab == VaultTab.GAMES) env.bundles.firstOrNull { it.id == id } else null
    if (pick == null && bundle == null) return
    val old = pick?.name ?: bundle?.name ?: ""
    var draft by rememberSaveable(id, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(old, TextRange(old.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(id) { focus.requestFocus() }
    if (pick != null) BallRow(pick.numbers, BallSize.SM) else Meta("${bundle!!.games.size}게임 · ${mdt(bundle.savedAtEpochMs)} 저장")
    Gap(12)
    OutlinedTextField(
        value = draft,
        // 한글은 글자를 조합하는 동안 길이가 잠깐 늘 수 있어, 넘친 입력만 버린다
        onValueChange = { v -> if (ItemName.limit(v.text) == v.text) draft = v },
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        label = { Text(if (pick != null) "번호 이름" else "게임 이름", style = LottoType.meta) },
        placeholder = { Text("예: 가족 생일", style = LottoType.body, color = lc.text3) },
        textStyle = LottoType.body.copy(color = lc.text),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { env.vm.saveName(tab, id, draft.text) }),
        shape = RoundedCornerShape(10.dp),
    )
    Meta("${ItemName.MAX}자까지 쓸 수 있습니다. 비워 두면 이름 없이 저장합니다.", Modifier.padding(top = 6.dp))
    env.ui.sheetMsg?.let { InlineMsg(it) }
    LButton("저장하기", { env.vm.saveName(tab, id, draft.text) }, Modifier.fillMaxWidth().padding(top = 14.dp), style = BtnStyle.PRIMARY, large = true)
}

@Composable
fun SavedDetailSheet(env: Env, id: String) {
    val s = env.saved.firstOrNull { it.id == id } ?: return
    val j = env.judgeSaved(s)
    val r = env.compareRound()
    BallRow(s.numbers, BallSize.LG, Modifier.fillMaxWidth(), hits = j?.hits, fill = true)
    Gap(14)
    Kv("저장한 시각", Fmt.full(Instant.ofEpochMilli(s.savedAtEpochMs)))
    Kv("뽑은 방식", if (s.manual) "직접 고른 번호" else Fmt.criteria(s.condition, s.candidateCount))
    Kv("${r}회와 비교", j?.let { "${it.matchCount}개 일치 · ${Fmt.rank(it)}" + if (it.hits.isNotEmpty()) " (맞은 숫자 ${it.hits.sorted().joinToString(", ")})" else "" } ?: "발표 전")
    TextBtn(if (s.name != null) "이름 바꾸기" else "이름 정하기", { env.vm.openName(VaultTab.PICKS, id) }, icon = Ic.PENCIL)
    Gap(12)
    BtnRow {
        LButton("공유하기", { env.vm.sharePick(listOf(s.numbers)) }, flex(), style = BtnStyle.PRIMARY, icon = Ic.CHAT, large = true)
        LButton("닫기", env.vm::closeSheet, flex(), large = true)
    }
}

@Composable
private fun Kv(k: String, v: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Meta(k)
        Text(v, style = LottoType.body, color = lc.text)
    }
}

/** 회차 선택 시트 (비교·직접 입력 공통). 발표 전 회차 포함, 누락 회차는 제외. */
@Composable
fun RoundPickSheet(env: Env, kind: RoundPickKind) {
    val cur = if (kind == RoundPickKind.COMPARE) env.compareRound() else env.ui.manual?.round
    val latest = env.draws.latest
    val rounds = env.vm.roundOptions(env.draws)
    // 1회~최신 전 회차(약 1,250개)이므로 지연 목록으로 그리고 현재 회차로 초기 스크롤 (G10)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (rounds.indexOf(cur) - 1).coerceAtLeast(0))
    LazyColumn(Modifier.fillMaxWidth().clip(RoundedCornerShape(0.dp)), state = state) {
        items(rounds, key = { it }) { r ->
            val pending = latest == null || r > latest
            RadioRow("${r}회", Fmt.date(DrawSchedule.drawDate(r)) + if (pending) " · 발표 전" else "", selected = r == cur) {
                env.vm.pickRound(kind, r)
            }
        }
    }
}

/** 번호 직접 저장: 로또 용지에 6개를 표시한다 (조건 뽑기와 같은 용지). */
@Composable
fun ManualSaveSheet(env: Env) {
    val picked = env.ui.manualPick
    Meta("원하는 숫자 6개를 누르세요. 다시 누르면 지워집니다.")
    Gap(10)
    SlipNumberGrid(
        markOf = { if (it in picked) SlipMark.INCLUDE else SlipMark.NONE },
        onToggle = env.vm::toggleManualPick,
        hint = "${picked.size}/6 선택",
        includeLabel = null,
    )
    Gap(12)
}

/** 고른 숫자 미리보기 + 저장 (시트 아래 고정). */
@Composable
fun ManualSaveFooter(env: Env) {
    val picked = env.ui.manualPick
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            if (picked.isEmpty()) {
                Meta("아직 고른 숫자가 없습니다", Modifier.weight(1f))
            } else {
                BallRow(picked, BallSize.SM, Modifier.weight(1f), label = "고른 숫자 ")
                TextBtn("모두 지우기", env.vm::clearManualPick)
            }
        }
        env.ui.sheetMsg?.let { InlineMsg(it) }
        LButton(
            if (picked.size == 6) "저장하기" else "${6 - picked.size}개 더 고르세요",
            env.vm::saveManualPick,
            Modifier.fillMaxWidth(),
            style = BtnStyle.PRIMARY,
            icon = Ic.BOOKMARK,
            large = true,
            enabled = picked.size == 6,
        )
    }
}
