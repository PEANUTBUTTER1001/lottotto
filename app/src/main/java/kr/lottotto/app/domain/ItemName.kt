package kr.lottotto.app.domain

/** 보관함 번호·게임 이름 규칙 (R5): 공백을 정리하고 12자까지. 비면 null(이름 없음). */
object ItemName {
    const val MAX = 12

    fun clean(raw: String?): String? {
        val s = raw?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        return limit(s).trim().ifEmpty { null }
    }

    /** 그림 문자가 반으로 잘리지 않게 글자 단위로 자른다. */
    fun limit(s: String): String = if (s.codePointCount(0, s.length) <= MAX) s else s.substring(0, s.offsetByCodePoints(0, MAX))
}
