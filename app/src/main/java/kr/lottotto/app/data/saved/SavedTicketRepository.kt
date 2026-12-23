package kr.lottotto.app.data.saved

import kotlinx.serialization.Serializable
import kr.lottotto.app.data.JsonFileStore
import kr.lottotto.app.domain.Ticket
import kr.lottotto.app.domain.TicketSource

/** 구매한 종이 복권 (R7). QR 사진은 저장하지 않고 읽은 값만 기기에 보관한다 (SEC-001). */
@Serializable
data class SavedTicket(
    val id: String,
    val round: Int,
    val games: List<List<Int>>,
    val source: TicketSource,
    /** QR 끝 번호. 같은 용지를 두 번 저장하지 않게 한다. */
    val serial: String = "",
    val savedAtEpochMs: Long,
    /** 당첨금 수령 표시 시각. null이면 받기 전. */
    val claimedAtEpochMs: Long? = null,
) {
    fun toTicket() = Ticket(round, source, games, serial)
}

@Serializable
data class TicketFile(
    val version: Int = 1,
    val items: List<SavedTicket> = emptyList(),
)

class SavedTicketRepository(store: JsonFileStore<TicketFile>) :
    ItemRepository<SavedTicket, TicketFile>(store, TicketFile::items, { TicketFile(items = it) }, SavedTicket::id)
