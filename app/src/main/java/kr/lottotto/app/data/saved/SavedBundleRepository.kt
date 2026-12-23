package kr.lottotto.app.data.saved

import kotlinx.serialization.Serializable
import kr.lottotto.app.data.JsonFileStore
import kr.lottotto.app.domain.PickCondition

/** 저장한 게임: 최대 5게임을 통째로 묶은 한 항목 (R2·R3). */
@Serializable
data class SavedBundle(
    val id: String,
    val games: List<List<Int>>,
    val savedAtEpochMs: Long,
    val condition: PickCondition = PickCondition(),
    val candidateCount: Int = 45,
    val manual: Boolean = false,
    val name: String? = null,
)

@Serializable
data class BundleFile(
    val version: Int = 1,
    val items: List<SavedBundle> = emptyList(),
)

class SavedBundleRepository(store: JsonFileStore<BundleFile>) :
    ItemRepository<SavedBundle, BundleFile>(store, BundleFile::items, { BundleFile(items = it) }, SavedBundle::id)
