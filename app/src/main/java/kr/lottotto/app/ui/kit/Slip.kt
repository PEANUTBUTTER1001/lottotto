package kr.lottotto.app.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.lottotto.app.domain.ALL_NUMBERS

/** 종이 로또 용지 색 (테마와 무관한 실물 종이 표현). */
private object SlipInk {
    val paper = Color(0xFFFFF3F0)
    val paperEdge = Color(0xFFF2C9C2)
    val red = Color(0xFFD2382C)
    val redSoft = Color(0x66D2382C)
    val marker = Color(0xFF1B1B1F)
    val markerText = Color(0xFFFFFFFF)
}

enum class SlipMark { NONE, INCLUDE, EXCLUDE }

/**
 * 조건 바꿔 뽑기 숫자판 — 종이 로또 용지에 사인펜으로 표시하는 모양.
 * 한 줄 7칸(실제 용지 배치), 칸 폭이 48dp 미만이 되는 좁은 화면에서는 5칸으로 바뀐다 (NFR-A11Y-001).
 * 표시 상태는 색과 함께 `넣기`/`빼기` 글자로도 전달한다.
 */
@Composable
fun SlipNumberGrid(
    markOf: (Int) -> SlipMark,
    onToggle: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "번호를 눌러 표시하세요",
    header: (@Composable () -> Unit)? = null,
    /** 표시한 칸 아래 글자. null이면 색칠만 하고 화면 읽기에는 `선택함`으로 알린다. */
    includeLabel: String? = "넣기",
) {
    BoxWithConstraints(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SlipInk.paper)
            .border(1.dp, SlipInk.paperEdge, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        val gap = 4.dp
        val cols = if (maxWidth >= 48.dp * 7 + gap * 6) 7 else 5
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // 용지 머리: 지금 무엇을 고르는 중인지 용지와 같은 화면에 보이게 한다 (숨은 모드 방지)
            header?.invoke()
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("로또 6/45", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = SlipInk.red))
                Spacer(Modifier.weight(1f))
                Text(hint, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SlipInk.red))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(SlipInk.redSoft))
            ALL_NUMBERS.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { n -> SlipCell(n, markOf(n), Modifier.weight(1f), includeLabel) { onToggle(n) } }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SlipCell(n: Int, mark: SlipMark, modifier: Modifier, includeLabel: String?, onClick: () -> Unit) {
    // 손으로 칠한 느낌: 번호마다 고정된 작은 기울기
    val tilt = ((n * 37) % 7 - 3) * 0.8f
    Box(
        modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(4.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "$n"
                stateDescription = when (mark) {
                    SlipMark.INCLUDE -> if (includeLabel == null) "선택함" else "꼭 넣기"
                    SlipMark.EXCLUDE -> "빼기"
                    SlipMark.NONE -> "선택 안 함"
                }
            }
            .drawBehind {
                // 용지 칸의 [ ] 괄호
                val s = 1.5.dp.toPx()
                val tick = size.width * 0.18f
                val top = 4.dp.toPx()
                val bottom = size.height - 4.dp.toPx()
                val l = 3.dp.toPx()
                val r = size.width - 3.dp.toPx()
                drawLine(SlipInk.red, Offset(l, top), Offset(l, bottom), s)
                drawLine(SlipInk.red, Offset(l, top), Offset(l + tick, top), s)
                drawLine(SlipInk.red, Offset(l, bottom), Offset(l + tick, bottom), s)
                drawLine(SlipInk.red, Offset(r, top), Offset(r, bottom), s)
                drawLine(SlipInk.red, Offset(r, top), Offset(r - tick, top), s)
                drawLine(SlipInk.red, Offset(r, bottom), Offset(r - tick, bottom), s)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (mark == SlipMark.INCLUDE) {
            // 사인펜으로 칸을 칠한 표시
            Box(
                Modifier.matchParentSize().padding(horizontal = 7.dp, vertical = 7.dp)
                    .graphicsLayer { rotationZ = tilt }
                    .clip(RoundedCornerShape(3.dp))
                    .background(SlipInk.marker),
            )
        }
        if (mark == SlipMark.EXCLUDE) {
            Box(
                Modifier.matchParentSize().padding(10.dp).drawBehind {
                    val w = 3.dp.toPx()
                    drawLine(SlipInk.redSoft, Offset(0f, 0f), Offset(size.width, size.height), w, StrokeCap.Round)
                    drawLine(SlipInk.redSoft, Offset(size.width, 0f), Offset(0f, size.height), w, StrokeCap.Round)
                },
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$n",
                style = TextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = when (mark) {
                        SlipMark.INCLUDE -> SlipInk.markerText
                        SlipMark.EXCLUDE -> Color(0xFF8A6F6B)
                        SlipMark.NONE -> SlipInk.red
                    },
                ),
            )
            if (mark == SlipMark.EXCLUDE || (mark == SlipMark.INCLUDE && includeLabel != null)) {
                Text(
                    if (mark == SlipMark.INCLUDE) includeLabel.orEmpty() else "빼기",
                    modifier = if (mark == SlipMark.EXCLUDE) Modifier.clip(RoundedCornerShape(3.dp)).background(SlipInk.paper).padding(horizontal = 3.dp) else Modifier,
                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (mark == SlipMark.INCLUDE) SlipInk.markerText else SlipInk.red),
                )
            }
        }
    }
}
