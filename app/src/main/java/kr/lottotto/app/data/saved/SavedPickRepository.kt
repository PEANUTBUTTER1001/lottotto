package kr.lottotto.app.data.saved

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
    /** 사용자가 정한 이름 (1.1.0). 없으면 null. */
    val name: String? = null,
)

@Serializable
data class SavedFile(
    val version: Int = 1,
    val items: List<SavedPick> = emptyList(),
)

/** 저장한 번호 저장소. 최신 저장이 맨 앞. */
class SavedPickRepository(store: JsonFileStore<SavedFile>) :
    ItemRepository<SavedPick, SavedFile>(store, SavedFile::items, { SavedFile(items = it) }, SavedPick::id)
