package kr.lottotto.app.data.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kr.lottotto.app.data.JsonFileStore
import kr.lottotto.app.data.saved.SavedBundle
import kr.lottotto.app.data.saved.SavedPick
import kr.lottotto.app.data.saved.SavedTicket
import kr.lottotto.app.domain.ItemName
import kr.lottotto.app.domain.MAX_GAMES
import kr.lottotto.app.domain.TicketBook

/** 백업 파일 형식 (R21). 사용자가 고른 위치에만 만든다. */
@Serializable
data class BackupFile(
    val app: String = "",
    val version: Int = 1,
    val createdAtEpochMs: Long = 0,
    val numbers: List<SavedPick> = emptyList(),
    val games: List<SavedBundle> = emptyList(),
    val tickets: List<SavedTicket> = emptyList(),
)

data class VaultItems(val numbers: List<SavedPick>, val games: List<SavedBundle>, val tickets: List<SavedTicket>) {
    val isEmpty: Boolean get() = numbers.isEmpty() && games.isEmpty() && tickets.isEmpty()
}

sealed interface BackupRead {
    /** 로또또 백업이 아니거나 손상됨. */
    data object Invalid : BackupRead
    /** 더 새로운 앱에서 만든 파일. */
    data object Newer : BackupRead
    /** 이미 모두 있는 내용. */
    data object Nothing : BackupRead
    /** 새로 더할 항목. */
    data class Ready(val createdAtEpochMs: Long, val add: VaultItems) : BackupRead
}

/** 백업 만들기·읽기 (순수 함수). 읽기는 파일 전체를 검사한 뒤 없는 항목만 골라낸다. */
object Backup {
    const val APP = "로또또"
    const val VERSION = 1

    fun encode(items: VaultItems, nowMs: Long): String =
        JsonFileStore.JSON.encodeToString(BackupFile.serializer(), BackupFile(APP, VERSION, nowMs, items.numbers, items.games, items.tickets))

    fun read(text: String, have: VaultItems): BackupRead {
        val f = try {
            JsonFileStore.JSON.decodeFromString(BackupFile.serializer(), text.removePrefix("\uFEFF"))
        } catch (e: SerializationException) {
            return BackupRead.Invalid
        } catch (e: IllegalArgumentException) {
            return BackupRead.Invalid
        }
        if (f.app != APP) return BackupRead.Invalid
        if (f.version > VERSION) return BackupRead.Newer
        if (!f.numbers.all { ok(it.numbers) } || !f.games.all { okGames(it.games) } || !f.tickets.all { it.round in 1..MAX_ROUND && okGames(it.games) }) return BackupRead.Invalid

        val numbers = mutableListOf<SavedPick>()
        f.numbers.forEach { n -> if ((have.numbers + numbers).none { it.numbers.sorted() == n.numbers.sorted() }) numbers += n.copy(name = ItemName.clean(n.name)) }
        val games = mutableListOf<SavedBundle>()
        f.games.forEach { b -> if ((have.games + games).none { TicketBook.sameGames(it.games, b.games) }) games += b.copy(name = ItemName.clean(b.name)) }
        val tickets = mutableListOf<SavedTicket>()
        f.tickets.forEach { t -> if (!TicketBook.isDuplicate(t.toTicket(), (have.tickets + tickets).map(SavedTicket::toTicket))) tickets += t }

        // 다른 휴대폰에서 만든 항목과 이름표(id)가 겹치면 목록에서 구분되지 않으므로 새로 붙인다
        val add = VaultItems(
            uniqueIds(have.numbers.map { it.id }, numbers, SavedPick::id) { x, id -> x.copy(id = id) },
            uniqueIds(have.games.map { it.id }, games, SavedBundle::id) { x, id -> x.copy(id = id) },
            uniqueIds(have.tickets.map { it.id }, tickets, SavedTicket::id) { x, id -> x.copy(id = id) },
        )
        return if (add.isEmpty) BackupRead.Nothing else BackupRead.Ready(f.createdAtEpochMs, add)
    }

    private fun <T> uniqueIds(used: List<String>, list: List<T>, idOf: (T) -> String, withId: (T, String) -> T): List<T> {
        val seen = used.toMutableSet()
        return list.map { x ->
            var id = idOf(x)
            var n = 1
            while (id.isEmpty() || id in seen) id = "${idOf(x)}_r${n++}"
            seen += id
            if (id == idOf(x)) x else withId(x, id)
        }
    }

    private const val MAX_ROUND = 9999
    private fun ok(n: List<Int>) = n.size == 6 && n.toSet().size == 6 && n.all { it in 1..45 }
    private fun okGames(g: List<List<Int>>) = g.size in 1..MAX_GAMES && g.all(::ok)
}
