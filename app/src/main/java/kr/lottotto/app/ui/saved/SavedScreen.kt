package kr.lottotto.app.ui.saved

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

@Composable
fun SavedScreen(env: Env) {
    val vm = env.vm
    val list = env.saved
    if (list.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LIcon(Ic.BOOKMARK, tint = lc.text3, size = 40.dp)
            Text("저장한 번호가 없습니다", style = LottoType.title, color = lc.text)
            Text("번호를 뽑아 저장하거나, 아래 번호 직접 저장으로 원하는 숫자를 고르면 여기에 모입니다.", style = LottoType.body, color = lc.text2, textAlign = TextAlign.Center)
            Gap(8)
            LButton("번호 뽑기", vm::quickPick, style = BtnStyle.PRIMARY, icon = Ic.DICE, large = true)
        }
        return
    }
    val r = env.compareRound()
    val d = env.draws.draws[r]
    val js = list.map { env.judgeSaved(it) }
    val wins = js.count { it != null && it.rank > 0 }
    val best = js.filterNotNull().filter { it.rank > 0 }.minOfOrNull { it.rank }
    val sum = when {
        d == null && DrawSchedule.drawTime(r).toInstant().isAfter(env.now) -> "${r}회 추첨 전입니다. ${Fmt.md(DrawSchedule.drawDate(r))} 추첨 후 비교할 수 있습니다."
        d == null -> "${r}회 결과를 확인하고 있습니다. 확인되면 비교할 수 있습니다."
        wins > 0 -> "${list.size}개 중 ${wins}개 당첨 · 가장 높은 등수 ${best}등"
        else -> "${list.size}개 모두 당첨 없음"
    }

    // 비교 회차 선택·당첨번호를 화면 폭에 맞춰 채운다 (공은 폭에 맞춰 크기 조정, 최대 LG)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Meta("비교할 회차")
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, lc.lineStrong, RoundedCornerShape(10.dp))
                .clickable(role = Role.DropdownList) { vm.openRoundPick(RoundPickKind.COMPARE) }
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
    Text(sum, Modifier.padding(top = 10.dp, bottom = 12.dp).semantics { }, style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = lc.text)
    FlatList {
        list.forEachIndexed { i, s ->
            if (i > 0) RowDivider()
            val j = js[i]
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f).clickable(role = Role.Button) { vm.savedDetail(s.id) }.padding(vertical = 10.dp)
                        .clearAndSetSemantics {
                            contentDescription = "${Fmt.mdt(Instant.ofEpochMilli(s.savedAtEpochMs))} 저장, ${s.numbers.joinToString(", ")}" +
                                (j?.let { ", ${it.matchCount}개 일치, ${Fmt.rankLong(it)}" } ?: ", 발표 전")
                        },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BallRow(s.numbers, BallSize.SM, Modifier.weight(1f), hits = j?.hits)
                        Column(horizontalAlignment = Alignment.End) {
                            if (j == null) {
                                Text("발표 전", style = LottoType.meta, color = lc.text3)
                            } else {
                                val win = j.rank > 0
                                Text("${j.matchCount}개 일치", style = LottoType.label, color = if (win) lc.success else lc.text)
                                Text(Fmt.rankLong(j), style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = if (win) lc.success else lc.text3)
                            }
                        }
                    }
                    Meta("${Fmt.mdt(Instant.ofEpochMilli(s.savedAtEpochMs))} · ${if (s.manual) "직접 고른 번호" else Fmt.criteriaShort(s.condition)}")
                }
                IconBtn(Ic.MORE, "${Fmt.mdt(Instant.ofEpochMilli(s.savedAtEpochMs))} 번호 메뉴", { vm.savedMenu(s.id) })
            }
        }
    }
    Gap(12)
    Meta("이 앱에서 뽑거나 직접 골라 저장한 번호입니다. 구매한 복권과 다릅니다.")
}

@Composable
fun SavedActionsSheet(env: Env, id: String) {
    val s = env.saved.firstOrNull { it.id == id } ?: return
    BallRow(s.numbers, BallSize.MD, Modifier.padding(bottom = 10.dp))
    FlatList {
        ListRow("공유하기", onClick = { env.vm.sharePick(listOf(s.numbers)) }, leading = Ic.CHAT, chevron = false)
        RowDivider()
        ListRow("삭제", onClick = { env.vm.deleteSaved(id) }, leading = Ic.TRASH, chevron = false, titleColor = lc.danger)
    }
}

@Composable
fun SavedDetailSheet(env: Env, id: String) {
    val s = env.saved.firstOrNull { it.id == id } ?: return
    val j = env.judgeSaved(s)
    val r = env.compareRound()
    BallRow(s.numbers, BallSize.LG, hits = j?.hits)
    Gap(14)
    Kv("저장한 시각", Fmt.full(Instant.ofEpochMilli(s.savedAtEpochMs)))
    Kv("뽑은 방식", if (s.manual) "직접 고른 번호" else Fmt.criteria(s.condition, s.candidateCount))
    Kv("${r}회와 비교", j?.let { "${it.matchCount}개 일치 · ${Fmt.rank(it)}" + if (it.hits.isNotEmpty()) " (맞은 숫자 ${it.hits.sorted().joinToString(", ")})" else "" } ?: "추첨 전")
    Gap(16)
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
