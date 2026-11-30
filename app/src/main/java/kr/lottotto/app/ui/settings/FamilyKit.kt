package kr.lottotto.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kr.lottotto.app.ui.kit.Ic
import kr.lottotto.app.ui.kit.LIcon
import kr.lottotto.app.ui.theme.LottoType
import kr.lottotto.app.ui.theme.lc

/*
 * 설정 화면 패밀리룩 (pbtube android-app 설정 화면 기준).
 * 모양·색·구조는 pbtube를 따르고, 크기는 로또또 고령 사용자 기준(조작 영역 48dp 이상, 글자 16sp)을 유지한다.
 * - 카드: 모서리 14dp + 1dp 연한 테두리 + 옅은 그림자, 섹션 제목 13sp 굵게·들여쓰기 4dp
 * - 버튼·분할 선택은 앱 전체 공용 부품(ui/kit LButton·Seg)이 같은 규칙을 따른다
 */

private val CardShape = RoundedCornerShape(14.dp)
private val BtnShape = RoundedCornerShape(10.dp)

@Composable
fun FamilySection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp)) {
        Text(
            title,
            Modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() },
            style = LottoType.meta.copy(fontWeight = FontWeight.Bold),
            color = lc.text2,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CardShape,
            color = lc.surface,
            border = BorderStroke(1.dp, lc.line),
            shadowElevation = 1.dp,
        ) { Column(content = content) }
    }
}

enum class FamilyTone { OK, WAIT, ERR }

/** pbtube EngineHero 모양의 상태 머리: 48dp 원형 아이콘 + 제목·부제. */
@Composable
fun FamilyStatusHead(tone: FamilyTone, title: String, sub: String?) {
    val c = lc
    val (icon, fg, bg) = when (tone) {
        FamilyTone.OK -> Triple(Ic.CHECK, c.success, c.successSoft)
        FamilyTone.WAIT -> Triple(Ic.CLOCK, c.warning, c.warningSoft)
        FamilyTone.ERR -> Triple(Ic.ALERT, c.danger, c.dangerSoft)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { LIcon(icon, tint = fg) }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = LottoType.label, color = c.text)
            if (!sub.isNullOrBlank()) Text(sub, style = LottoType.meta, color = c.text3)
        }
    }
}

/** pbtube ComponentRow: 확인 아이콘 + 이름 + 값. */
@Composable
fun FamilyInfoRow(ok: Boolean, name: String, value: String) {
    val c = lc
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LIcon(if (ok) Ic.CHECK else Ic.ALERT, tint = if (ok) c.success else c.warning, size = 18.dp)
        Text(name, Modifier.weight(1f), style = LottoType.meta, color = c.text2)
        Text(value, style = LottoType.meta.copy(fontWeight = FontWeight.SemiBold), color = c.text, textAlign = TextAlign.End)
    }
}
