package kr.lottotto.app.ui.settings

import kr.lottotto.app.ui.DocName

/** 문서 블록: 소제목·문단·목록·시행일. */
sealed interface DocBlock {
    data class H(val text: String) : DocBlock
    data class P(val text: String) : DocBlock
    data class Ul(val items: List<String>) : DocBlock
    data class Eff(val text: String) : DocBlock
}

data class License(val name: String, val license: String, val holder: String, val use: String)

/** 앱 정보 문서 (FR-010·BIZ-001). 프로토타입 DocDialog 문구 1:1. */
object AppDocs {
    private const val EFFECTIVE = "시행일 2026년 12월 1일"

    fun title(d: DocName) = when (d) {
        DocName.HELP -> "도움말"
        DocName.PRIVACY -> "개인정보 처리방침"
        DocName.LICENSE -> "오픈소스 라이선스"
        DocName.TERMS -> "이용 안내"
    }

    fun blocks(d: DocName): List<DocBlock> = when (d) {
        DocName.HELP -> listOf(
            DocBlock.H("번호 뽑기"), DocBlock.P("홈에서 번호 뽑기를 누르면 숫자 6개가 바로 나옵니다. 저장하거나 공유할 수 있습니다."),
            DocBlock.H("조건 설정"), DocBlock.P("많이 나온 숫자, 적게 나온 숫자, 꼭 넣을 숫자, 뺄 숫자, 홀짝 3개씩을 고를 수 있습니다."),
            DocBlock.H("종이 복권 확인"), DocBlock.P("복권의 QR을 네모 안에 맞추면 결과가 나옵니다.\nQR이 읽히지 않으면 직접 입력을 눌러 주세요."),
            DocBlock.H("저장한 번호"), DocBlock.P("비교할 회차를 고르면 맞은 개수와 등수가 나옵니다."),
            DocBlock.H("글씨 크기"), DocBlock.P("설정 › 화면에서 바꿀 수 있습니다."),
        )
        DocName.PRIVACY -> listOf(
            DocBlock.H("한눈에 보기"), DocBlock.Ul(listOf("가입 없이 씁니다.", "저장한 번호는 이 휴대폰에만 보관합니다.", "복권 QR 사진은 저장하지 않습니다.")),
            DocBlock.H("보관 정보"), DocBlock.Ul(listOf("저장한 번호와 저장한 시각", "테마·글씨 크기 설정")),
            DocBlock.H("연결하는 곳"), DocBlock.Ul(listOf("당첨번호 확인: 동행복권 공식 발표 결과", "카카오톡: 공유하기를 누를 때만")),
            DocBlock.H("사용하는 권한"), DocBlock.Ul(listOf("카메라: 종이 복권 QR을 읽을 때만")),
            DocBlock.H("정보 지우기"), DocBlock.P("설정 › 정리 › 저장한 번호 모두 지우기 또는 앱 삭제로 모두 지워집니다."),
            DocBlock.Eff(EFFECTIVE),
        )
        DocName.TERMS -> listOf(
            DocBlock.H("판매하지 않습니다"), DocBlock.P("이 앱은 복권을 팔거나 구매를 대신하지 않습니다."),
            DocBlock.H("번호와 확률"), DocBlock.P("뽑은 번호는 당첨 확률을 바꾸지 않습니다.\n1게임의 1등 확률은 814만 5,060분의 1입니다."),
            DocBlock.H("당첨 확인"), DocBlock.P("앱의 결과는 참고용입니다.\n최종 기준은 동행복권 공식 결과와 실물 복권입니다."),
            DocBlock.H("구매 연령"), DocBlock.P("복권은 만 19세 이상만 살 수 있습니다."),
            DocBlock.Eff(EFFECTIVE),
        )
        DocName.LICENSE -> emptyList()
    }

    /** 실제 포함 의존성 기준 (G9). 의존성 변경 시 함께 갱신한다. */
    val LICENSES = listOf(
        License("Kotlin", "Apache License 2.0", "JetBrains s.r.o.", "앱을 만든 프로그래밍 언어"),
        License("Jetpack Compose", "Apache License 2.0", "The Android Open Source Project", "화면 구성"),
        License("AndroidX Core·Activity·Lifecycle", "Apache License 2.0", "The Android Open Source Project", "앱 기본 동작과 화면 상태 관리"),
        License("CameraX", "Apache License 2.0", "The Android Open Source Project", "카메라 미리보기와 촬영"),
        License("ZXing", "Apache License 2.0", "ZXing authors", "QR 코드 읽기"),
        License("kotlinx.serialization", "Apache License 2.0", "JetBrains s.r.o.", "저장한 번호 보관"),
        License("kotlinx.coroutines", "Apache License 2.0", "JetBrains s.r.o.", "비동기 처리"),
        License("Kakao SDK for Android", "Apache License 2.0", "Kakao Corp.", "카카오톡으로 보내기"),
    )
}
