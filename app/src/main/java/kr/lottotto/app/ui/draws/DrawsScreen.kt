package kr.lottotto.app.ui.draws

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kr.lottotto.app.domain.DrawSchedule
import kr.lottotto.app.domain.DrawStatus
import kr.lottotto.app.ui.Env
import kr.lottotto.app.ui.Gap
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.home.DrawHero
import kr.lottotto.app.ui.home.DrawSummary
import kr.lottotto.app.ui.kit.BallRow
import kr.lottotto.app.ui.kit.BallSize
import kr.lottotto.app.ui.kit.FlatList
import kr.lottotto.app.ui.kit.ListRow
import kr.lottotto.app.ui.kit.Meta
import kr.lottotto.app.ui.kit.RowDivider
import kr.lottotto.app.ui.kit.SecTitle
import kr.lottotto.app.ui.theme.lc

/** 당첨번호 (FR-007): 최신 회차·확인 중·실패·지난 회차 12개 단위 무한 스크롤. */
@Composable
fun DrawsScreen(env: Env) {
    if (env.status == DrawStatus.Initial) {
        Column(Modifier.semantics { contentDescription = "당첨번호를 불러오는 중" }) {
            Gap(14)
            Box(Modifier.fillMaxWidth(0.4f).height(32.dp).clip(RoundedCornerShape(8.dp)).background(lc.surface2))
            Gap(8)
            Box(Modifier.fillMaxWidth(0.65f).height(16.dp).clip(RoundedCornerShape(8.dp)).background(lc.surface2))
            Gap(18)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { repeat(6) { Box(Modifier.size(52.dp).clip(CircleShape).background(lc.surface2)) } }
            repeat(3) { Gap(22); Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(8.dp)).background(lc.surface2)) }
        }
        return
    }
    DrawSummary(env)
    val d = env.draws
    val latest = d.latest ?: return
    val min = d.minRound ?: return
    SecTitle("지난 회차")
    FlatList {
        var shown = 0
        var r = latest - 1
        while (r >= min && shown < env.ui.drawCount) {
            if (shown > 0) RowDivider()
            val draw = d.draws[r]
            if (draw == null) {
                ListRow("${r}회 · ${Fmt.md(DrawSchedule.drawDate(r))}", meta = "결과를 확인하고 있습니다", chevron = false)
            } else {
                val round = r
                ListRow("${r}회 · ${Fmt.md(draw.drawDate)}", onClick = { env.vm.openRound(round) }, sub = {
                    Gap(6)
                    BallRow(draw.numbers, BallSize.SM, bonus = draw.bonus, showBonusCap = false, label = "${round}회 ")
                })
            }
            shown++
            r--
        }
    }
    // 더 보기는 무한 스크롤(App.kt)로 자동 적재. 끝에 닿으면 안내만 표시한다.
    if (latest - 1 - env.ui.drawCount < min) {
        Gap(14)
        Meta("${min}회까지 볼 수 있습니다", Modifier.fillMaxWidth(), align = TextAlign.Center)
    }
}

@Composable
fun DrawDetailScreen(env: Env, round: Int) {
    DrawHero(env, round, label = null, shareLabel = "결과 보내기")
}
