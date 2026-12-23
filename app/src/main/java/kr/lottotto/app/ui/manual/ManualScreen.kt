package kr.lottotto.app.ui.manual

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.Gap
import kr.lottotto.app.ui.RoundPickKind
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.generate.InlineMsg
import kr.lottotto.app.ui.ManualMode
import kr.lottotto.app.ui.kit.Note
import kr.lottotto.app.ui.kit.Ball
import kr.lottotto.app.ui.kit.BallSize
import kr.lottotto.app.ui.kit.BtnStyle
import kr.lottotto.app.ui.kit.FlatList
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.LButton
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.kit.ListRow
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.SlipMark
import kr.lottotto.app.ui.kit.SlipNumberGrid
import kr.lottotto.app.ui.kit.TextBtn
import kr.lottotto.app.ui.theme.Dimens
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc

/** 직접 입력 (FR-006): 회차 선택(발표 전 포함), A~E 최대 5게임, 게임당 6개. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManualScreen(env: Env) {
    val vm = env.vm
    val m = env.ui.manual ?: return
    val g = m.games[m.active]
    val letter = Fmt.GAME_LETTERS[m.active]
    val pending = env.draws.latest == null || m.round > (env.draws.latest ?: 0)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dimens.gutter, vertical = 4.dp)) {
            if (m.mode == ManualMode.GAME) {
                Note("A~E게임에 숫자를 6개씩 고르세요. 비워 둔 게임은 빼고 저장합니다.", Modifier.padding(top = 4.dp))
            } else {
            Meta("회차", Modifier.padding(top = 4.dp, bottom = 4.dp))
            FlatList {
                ListRow(
                    "${m.round}회 · ${Fmt.md(DrawSchedule.drawDate(m.round))} 추첨" + if (pending) " · 발표 전" else "",
                    onClick = { vm.openRoundPick(RoundPickKind.MANUAL) }, chevron = false,
                    trailing = { LIcon(Ic.DOWN, tint = lc.text3) },
                )
            }
            }
            Text("게임", Modifier.padding(top = 16.dp, bottom = 6.dp), style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = lc.text2)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                m.games.forEachIndexed { i, x ->
                    val on = i == m.active
                    Row(
                        Modifier.heightIn(min = Dimens.touch).widthIn(min = 64.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (on) lc.primarySoft else lc.surface)
                            .border(1.dp, if (on) lc.primary else lc.lineStrong, RoundedCornerShape(10.dp))
                            .semantics { selected = on }
                            .clearAndSetSemantics { contentDescription = "${Fmt.GAME_LETTERS[i]}게임 ${x.size}개 선택" + if (on) ", 선택됨" else "" }
                            .clickable(role = Role.Tab) { vm.manual { it.select(i) } }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(Fmt.GAME_LETTERS[i].toString(), style = LottoType.label.copy(fontWeight = FontWeight.ExtraBold), color = lc.text)
                        if (x.size == 6) LIcon(Ic.CHECK, tint = lc.success, size = 18.dp) else Meta("${x.size}/6")
                    }
                }
                if (m.canAdd) {
                    LButton("게임 추가", { vm.manual { it.add() } }, icon = Ic.PLUS, small = true)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${letter}게임 · ${g.size}/6", Modifier.weight(1f), style = LottoType.label, color = lc.text)
                TextBtn("지우기", { vm.manual { it.clearActive() } }, enabled = g.isNotEmpty())
                if (m.games.size > 1 && m.mode != ManualMode.GAME) TextBtn("게임 빼기", { vm.manual { it.removeActive() } }, color = lc.danger)
            }
            Row(Modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                g.sorted().forEach { Ball(it, BallSize.SM) }
                repeat(6 - g.size) {
                    val d = (BallSize.SM.diameter * kr.lottotto.app.ui.kit.ballScale()).dp
                    Box(Modifier.size(d).border(2.dp, lc.lineStrong, CircleShape))
                }
            }
            Gap(10)
            // 조건 뽑기·번호 직접 저장과 같은 로또 용지 숫자판
            SlipNumberGrid(
                markOf = { if (it in g) SlipMark.INCLUDE else SlipMark.NONE },
                onToggle = { n -> vm.manual { it.toggle(n) } },
                hint = "${letter}게임 ${g.size}/6 선택",
                includeLabel = null,
            )
            m.msg?.let { InlineMsg(it) }
            Spacer(Modifier.heightIn(min = 16.dp))
        }
        HorizontalDivider(color = lc.line)
        Column(Modifier.fillMaxWidth().background(lc.bg).padding(horizontal = Dimens.gutter, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val label = when (m.mode) {
                ManualMode.CHECK -> "결과 확인"
                ManualMode.SAVE -> "용지 저장"
                ManualMode.GAME -> if (m.complete) "${m.filled.size}게임 저장하기" else "저장하기"
            }
            LButton(label, vm::manualSubmit, Modifier.fillMaxWidth(), style = BtnStyle.PRIMARY, icon = if (m.mode == ManualMode.GAME) Ic.BOOKMARK else null, large = true, enabled = m.complete)
            if (!m.complete) {
                val p = m.partial
                Meta(
                    when {
                        m.mode != ManualMode.GAME -> "모든 게임에 숫자 6개를 골라 주세요"
                        p != null -> "${Fmt.GAME_LETTERS[p]}게임 숫자를 ${6 - m.games[p].size}개 더 고르세요"
                        else -> "숫자를 골라 주세요"
                    },
                    Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
