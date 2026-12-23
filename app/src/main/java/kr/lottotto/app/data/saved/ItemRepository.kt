package kr.lottotto.app.data.saved

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kr.lottotto.app.data.JsonFileStore

/**
 * 보관함 목록 공통 저장소: 저장·수정·삭제·되돌리기·모두 지우기.
 * 파일에 쓴 뒤에만 목록을 바꾼다. 쓰지 못하면 목록을 그대로 두고 실패를 알려,
 * 저장되지 않은 것을 저장했다고 안내하지 않게 한다 (R25).
 */
abstract class ItemRepository<T, F>(
    private val store: JsonFileStore<F>,
    private val unwrap: (F) -> List<T>,
    private val wrap: (List<T>) -> F,
    private val idOf: (T) -> String,
) {
    private val _items = MutableStateFlow<List<T>>(emptyList())
    val items: StateFlow<List<T>> = _items.asStateFlow()

    fun load() {
        _items.value = unwrap(store.read())
    }

    fun find(id: String): T? = _items.value.firstOrNull { idOf(it) == id }

    fun add(item: T): Boolean = commit(listOf(item) + _items.value)

    fun update(id: String, change: (T) -> T): Boolean = commit(_items.value.map { if (idOf(it) == id) change(it) else it })

    /** 삭제 후 되돌리기용 (원래 위치, 항목)을 반환. 없는 항목이거나 저장하지 못하면 null. */
    fun remove(id: String): Pair<Int, T>? {
        val list = _items.value
        val idx = list.indexOfFirst { idOf(it) == id }
        if (idx < 0) return null
        return if (commit(list.toMutableList().apply { removeAt(idx) })) idx to list[idx] else null
    }

    fun restore(index: Int, item: T): Boolean {
        val list = _items.value
        if (list.any { idOf(it) == idOf(item) }) return true
        return commit(list.toMutableList().apply { add(index.coerceIn(0, list.size), item) })
    }

    fun clearAll(): Boolean = commit(emptyList())

    /** 목록 전체 교체 (백업 불러오기와 그 되돌리기). */
    fun replaceAll(list: List<T>): Boolean = commit(list)

    private fun commit(list: List<T>): Boolean = try {
        store.write(wrap(list))
        _items.value = list
        true
    } catch (e: java.io.IOException) {
        android.util.Log.e("ItemRepository", "보관함 파일 쓰기 실패", e)
        false
    }
}
