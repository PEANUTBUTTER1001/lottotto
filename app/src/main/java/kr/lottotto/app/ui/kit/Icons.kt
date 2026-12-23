package kr.lottotto.app.ui.kit

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kr.lottotto.app.ui.theme.lc

/** 프로토타입 아이콘 경로(P) 1:1 이식. 24×24 선 아이콘. 뜻은 항상 한글 버튼명으로 병기한다. */
enum class Ic(val path: String) {
    HOME("M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"),
    BOOKMARK("M6 3h12v18l-6-4.5L6 21z"),
    DRAWS("M4 6h16v14H4zM4 10h16M8 3v4M16 3v4M9 15l2 2 4-4"),
    TUNE("M4 7h9M17 7h3M4 17h3M11 17h9M15 5v4M9 15v4"),
    BACK("M20 12H5M11 5l-7 7 7 7"),
    QR("M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h3v3h-3zM18 18h3v3h-3zM20 14h1M14 20h1"),
    CHAT("M12 4c4.97 0 9 3.13 9 7s-4.03 7-9 7c-.9 0-1.77-.1-2.6-.3L5 20l1-3.6C4.15 15.1 3 13.15 3 11c0-3.87 4.03-7 9-7z"),
    PLUS("M12 5v14M5 12h14"),
    CLOSE("M6 6l12 12M18 6 6 18"),
    CHECK("M5 12.5l4.5 4.5L19 7"),
    CHEV("M9 5l7 7-7 7"),
    DOWN("M6 9l6 6 6-6"),
    MORE("M12 5h.01M12 12h.01M12 19h.01"),
    REFRESH("M20 12a8 8 0 1 1-2.34-5.66M20 4v5h-5"),
    DICE("M5 4h14a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM8.5 8.5h.01M15.5 8.5h.01M12 12h.01M8.5 15.5h.01M15.5 15.5h.01"),
    CAMOFF("M3 3l18 18M9.5 5H15l1.5 2H20a1 1 0 0 1 1 1v9.5M17.5 19H4a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1h2.5M10 10.5a3 3 0 0 0 4 4"),
    CAM("M4 7h3l1.5-2h7L17 7h3a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1zM12 16a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z"),
    FLASH("M13 2 4 14h7l-1 8 9-12h-7z"),
    PENCIL("M4 20h4L19 9l-4-4L4 16zM14 6l4 4"),
    HELP("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM9.5 9.3a2.6 2.6 0 1 1 3.6 2.4c-.7.3-1.1.9-1.1 1.6v.4M12 17h.01"),
    TRASH("M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"),
    SHIELD("M12 3l8 3v6c0 4.5-3.4 8-8 9-4.6-1-8-4.5-8-9V6zM9 12l2 2 4-4"),
    SUN("M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"),
    MOON("M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z"),
    PHONE("M7 3h10v18H7zM11 18h2"),
    INFO("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 11v5M12 8h.01"),
    ALERT("M12 3.5 2.5 20h19zM12 10v4.5M12 17.5h.01"),
    STATS("M5 20V11M12 20V4M19 20v-6"),
    WIFI("M2 8.5a15 15 0 0 1 20 0M5.5 12a10 10 0 0 1 13 0M9 15.5a5 5 0 0 1 6 0M12 19h.01"),
    BELL("M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4"),
    SAVE("M12 4v11M7.5 11l4.5 4.5 4.5-4.5M4 20h16"),
    LOAD("M12 15.5V4.5M7.5 9 12 4.5 16.5 9M4 20h16"),
    TICKET("M5 3h14v18l-2.3-1.6L14.3 21 12 19.4 9.7 21l-2.4-1.6L5 21zM9 8h6M9 12h6"),
    CLOCK("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2");

    val vector: ImageVector by lazy {
        ImageVector.Builder(name.lowercase(), 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = addPathNodes(path),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
    }
}

/** 장식 아이콘 (화면 읽기에서 숨김 — 뜻은 옆 한글 문구로 전달). */
@Composable
fun LIcon(icon: Ic, modifier: Modifier = Modifier, tint: Color = lc.text, size: Dp = 24.dp) {
    Icon(icon.vector, contentDescription = null, modifier = modifier.size(size), tint = tint)
}
