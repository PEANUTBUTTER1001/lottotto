package kr.lottotto.app.data.draw

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kr.lottotto.app.data.JsonFileStore
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** 새 회차 공급원. */
interface DrawSource {
    /** 원격 갱신 경로가 설정돼 있는지. false면 번들·캐시 데이터만 사용. */
    val available: Boolean

    /** 등위별 당첨 결과(`prize`)를 함께 주는지. 거짓이면 당첨금이 없다는 이유로 다시 조회하지 않는다. */
    val providesPrize: Boolean

    /** [from]~[to]회 결과를 받는다. 범위를 다룰 수 없는 공급원은 가진 전체를 돌려준다. */
    suspend fun fetch(from: Int, to: Int): Result<List<DrawDto>>
}

/** 운영자 호스팅 JSON(`DrawFile` 형식)을 내려받는다. 추가 라이브러리 없이 HttpURLConnection 사용. */
class RemoteDrawSource(private val url: String) : DrawSource {
    override val available: Boolean = url.isNotBlank()

    /** 운영자 JSON은 엑셀 변환본처럼 당첨금이 없을 수 있다 (있으면 반영은 한다). */
    override val providesPrize: Boolean = false

    override suspend fun fetch(from: Int, to: Int): Result<List<DrawDto>> = withContext(Dispatchers.IO) {
        if (!available) return@withContext Result.failure(IOException("갱신 주소가 설정되지 않았습니다."))
        runCatching { JsonFileStore.JSON.decodeFromString(DrawFile.serializer(), httpGet(url)).draws }
    }
}

/**
 * 동행복권 당첨결과 조회(`/lt645/selectPstLt645Info.do`)를 직접 읽는다.
 * 문서화된 공개 API가 아니므로 응답 형식이 바뀌면 실패로 처리하고 마지막 검증 데이터를 유지한다.
 * 결과는 [DrawValidator]를 거쳐야 반영된다.
 */
class OfficialDrawSource(
    private val endpoint: String = ENDPOINT,
    private val clock: () -> Instant = Instant::now,
) : DrawSource {
    override val available: Boolean = true
    override val providesPrize: Boolean = true

    override suspend fun fetch(from: Int, to: Int): Result<List<DrawDto>> = withContext(Dispatchers.IO) {
        runCatching { parse(httpGet("$endpoint?srchStrLtEpsd=$from&srchEndLtEpsd=$to"), clock()) }
    }

    @Serializable
    data class Response(val data: Data? = null)

    @Serializable
    data class Data(val list: List<Item> = emptyList())

    /** 공식 응답 한 회차. 쓰지 않는 필드는 무시한다. */
    @Serializable
    data class Item(
        val ltEpsd: Int,
        val ltRflYmd: String,
        val tm1WnNo: Int, val tm2WnNo: Int, val tm3WnNo: Int, val tm4WnNo: Int, val tm5WnNo: Int, val tm6WnNo: Int,
        val bnsWnNo: Int,
        val rnk1WnNope: Long? = null, val rnk1WnAmt: Long? = null, val rnk1SumWnAmt: Long? = null,
        val rnk2WnNope: Long? = null, val rnk2WnAmt: Long? = null, val rnk2SumWnAmt: Long? = null,
        val rnk3WnNope: Long? = null, val rnk3WnAmt: Long? = null, val rnk3SumWnAmt: Long? = null,
        val rnk4WnNope: Long? = null, val rnk4WnAmt: Long? = null, val rnk4SumWnAmt: Long? = null,
        val rnk5WnNope: Long? = null, val rnk5WnAmt: Long? = null, val rnk5SumWnAmt: Long? = null,
        val winType1: Int? = null, val winType2: Int? = null, val winType3: Int? = null,
    )

    companion object {
        const val ENDPOINT = "https://www.dhlottery.co.kr/lt645/selectPstLt645Info.do"
        private val YMD = DateTimeFormatter.BASIC_ISO_DATE

        /** 공식 응답 → 앱 원본 형식. `data.list`가 없으면 형식 변경으로 보고 실패시킨다. */
        fun parse(body: String, checkedAt: Instant): List<DrawDto> {
            val res = JsonFileStore.JSON.decodeFromString(Response.serializer(), body)
            val list = res.data?.list ?: throw IOException("당첨결과 응답 형식이 바뀌었습니다.")
            return list.map { it.toDto(checkedAt) }
        }

        private fun Item.toDto(checkedAt: Instant): DrawDto {
            val winners = listOf(rnk1WnNope, rnk2WnNope, rnk3WnNope, rnk4WnNope, rnk5WnNope)
            val per = listOf(rnk1WnAmt, rnk2WnAmt, rnk3WnAmt, rnk4WnAmt, rnk5WnAmt)
            val total = listOf(rnk1SumWnAmt, rnk2SumWnAmt, rnk3SumWnAmt, rnk4SumWnAmt, rnk5SumWnAmt)
            val by = listOf(winType1, winType2, winType3)
            val prize = if ((winners + per + total).all { it != null } && by.all { it != null }) {
                PrizeDto(winners.map { it!! }, per.map { it!! }, total.map { it!! }, by.map { it!! })
            } else {
                null
            }
            // 날짜를 읽지 못하면 검증기가 "추첨일 형식 오류"로 거부하도록 원문을 넘긴다
            val date = runCatching { LocalDate.parse(ltRflYmd, YMD).toString() }.getOrDefault(ltRflYmd)
            return DrawDto(
                round = ltEpsd,
                date = date,
                numbers = listOf(tm1WnNo, tm2WnNo, tm3WnNo, tm4WnNo, tm5WnNo, tm6WnNo),
                bonus = bnsWnNo,
                checkedAt = checkedAt.toString(),
                prize = prize,
            )
        }
    }
}

private fun httpGet(url: String): String {
    val conn = URL(url).openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("Accept", "application/json")
        if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
        return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        conn.disconnect()
    }
}
