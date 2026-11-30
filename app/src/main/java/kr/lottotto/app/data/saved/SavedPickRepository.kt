package kr.lottotto.app.data.saved

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kr.lottotto.app.data.JsonFileStore
import kr.lottotto.app.domain.PickCondition

/** 저장한 번호 (가입 없이 기기에만 보관, SEC-001). candidateCount는 빈도 모드 후보 개수(G8). */
@Serializable
data class SavedPick(
    val id: String,
    val numbers: List<Int>,
    val savedAtEpochMs: Long,
    val condition: PickCondition = PickCondition(),
    val candidateCount: Int = 45,
    /** 뽑기 없이 사용자가 직접 고른 번호. */
    val manual: Boolean = false,
)

@Serializable
data class SavedFile(
    val version: Int = 1,
    val items: List<SavedPick> = emptyList(),
)

/** 저장·삭제·되돌리기·모두 지우기. 최신 저장이 맨 앞. */
class SavedPickRepository(private val store: JsonFileStore<SavedFile>) {
    private val _items = MutableStateFlow<List<SavedPick>>(emptyList())
    val items: StateFlow<List<SavedPick>> = _items.asStateFlow()

    fun load() {
        _items.value = store.read().items
    }

    fun add(item: SavedPick) = commit(listOf(item) + _items.value)

    /** 삭제 후 되돌리기용 (원래 위치, 항목)을 반환. */
    fun remove(id: String): Pair<Int, SavedPick>? {
        val list = _items.value
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return null
        val item = list[idx]
        commit(list.toMutableList().apply { removeAt(idx) })
        return idx to item
    }

    fun restore(index: Int, item: SavedPick) {
        if (_items.value.any { it.id == item.id }) return
        val list = _items.value.toMutableList()
        list.add(index.coerceIn(0, list.size), item)
        commit(list)
    }

    fun clearAll() = commit(emptyList())

    private fun commit(list: List<SavedPick>) {
        _items.value = list
        try {
            store.write(SavedFile(items = list))
        } catch (e: java.io.IOException) {
            // 화면 상태는 유지하고 다음 변경 시 다시 저장을 시도한다.
            android.util.Log.e("SavedPickRepository", "저장한 번호 파일 쓰기 실패", e)
        }
    }
}
