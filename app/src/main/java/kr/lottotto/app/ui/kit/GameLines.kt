package kr.lottotto.app.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kr.lottotto.app.domain.Judgement
import kr.lottotto.app.ui.format.Fmt
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc

/** 글씨가 크거나 폭이 좁아 번호 옆에 결과를 둘 수 없는 화면인지. 이때는 결과를 번호 아래로 내린다. */
@Composable
fun crowded(): Boolean = LocalDensity.current.fontScale * 412f / LocalConfiguration.current.screenWidthDp >= 1.3f

/** 등수만: 5등 / 낙첨 (보관함, R6). 판정 전이면 `발표 전`. */
@Composable
fun RankOnly(j: Judgement?, modifier: Modifier = Modifier) {
    val win = j != null && j.rank > 0
    Text(
        j?.let(Fmt::rank) ?: "발표 전",
        modifier,
        style = LottoType.label.copy(fontWeight = if (win) FontWeight.ExtraBold else FontWeight.SemiBold),
        color = if (win) lc.success else lc.text3,
        textAlign = TextAlign.End,
        maxLines = 1,
    )
}

/**
 * A~E 게임별 번호와 결과.
 * @param rankOnly true면 등수만(보관함), false면 `N개 일치`와 등수(바로 확인)
 */
@Composable
fun GameLines(games: List<List<Int>>, js: List<Judgement>?, rankOnly: Boolean, modifier: Modifier = Modifier, rowPadding: Dp = 10.dp, dividers: Boolean = true) {
    val stacked = crowded()
    Column(modifier.fillMaxWidth()) {
        games.forEachIndexed { i, g ->
            if (dividers && i > 0) RowDivider()
            val j = js?.get(i)
            val result: @Composable () -> Unit = { if (j != null) if (rankOnly) RankOnly(j, Modifier.widthIn(min = 36.dp)) else MatchAndRank(j, stacked) }
            Row(Modifier.fillMaxWidth().padding(vertical = rowPadding), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Fmt.GAME_LETTERS[i].toString(), Modifier.width(22.dp), style = LottoType.label.copy(fontWeight = FontWeight.ExtraBold), color = lc.text2, maxLines = 1, softWrap = false)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BallRow(g, BallSize.SM, Modifier.fillMaxWidth(), hits = j?.hits, label = "${Fmt.GAME_LETTERS[i]}게임 ", fill = true)
                    if (stacked) result()
                }
                if (!stacked) result()
            }
        }
    }
}

@Composable
private fun MatchAndRank(j: Judgement, inline: Boolean) {
    val win = j.rank > 0
    val count: @Composable () -> Unit = { Text("${j.matchCount}개 일치", style = LottoType.label, color = if (win) lc.success else lc.text) }
    val rank: @Composable () -> Unit = { Text(Fmt.rankLong(j), style = LottoType.meta.copy(fontWeight = FontWeight.Bold), color = if (win) lc.success else lc.text3) }
    if (inline) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { count(); rank() }
    else Column(horizontalAlignment = Alignment.End) { count(); rank() }
}
