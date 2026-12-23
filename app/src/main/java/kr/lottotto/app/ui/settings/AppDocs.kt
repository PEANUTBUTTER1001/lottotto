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
    private const val EFFECTIVE = "시행일 2026년 12월 23일"

    fun title(d: DocName) = when (d) {
        DocName.HELP -> "도움말"
        DocName.PRIVACY -> "개인정보 처리방침"
        DocName.LICENSE -> "오픈소스 라이선스"
        DocName.TERMS -> "이용 안내"
    }

    fun blocks(d: DocName): List<DocBlock> = when (d) {
        DocName.HELP -> listOf(
            DocBlock.H("보관함"), DocBlock.P("번호는 숫자 6개를 한 줄씩, 게임은 최대 5게임을 통째로 저장합니다.\n1게임을 뽑아 저장하면 번호에, 5게임을 뽑아 저장하면 게임에 들어갑니다.\n원하는 숫자 6개는 번호 직접 저장에서 골라 저장할 수 있습니다.\n오른쪽 점 세 개를 누르면 이름을 정할 수 있습니다."),
            DocBlock.H("용지 저장"), DocBlock.P("복권을 산 뒤 보관함 › 내 용지에서 용지 저장을 누르고 QR을 찍어 두세요. 여러 장을 이어서 찍을 수 있습니다.\n추첨이 끝나면 다시 찍지 않아도 결과가 나옵니다."),
            DocBlock.H("바로 당첨 확인"), DocBlock.P("지난 복권은 당첨 확인을 눌러 QR을 찍으면 바로 결과가 나옵니다.\nQR이 읽히지 않으면 직접 입력을 눌러 주세요."),
            DocBlock.H("알림"), DocBlock.P("설정 › 알림에서 구매일과 추첨 결과를 알려 주도록 켤 수 있습니다. 결과 알림에 당첨번호를 표시할지도 고를 수 있습니다."),
            DocBlock.H("번호 뽑기"), DocBlock.P("홈에서 번호 뽑기를 누르면 숫자 6개가 바로 나옵니다. 조건 설정에서 넣을 숫자와 뺄 숫자를 고를 수 있습니다."),
            DocBlock.H("휴대폰을 바꿀 때"), DocBlock.P("설정 › 백업에서 파일을 만들고, 새 휴대폰에서 불러오세요."),
            DocBlock.H("글씨 크기"), DocBlock.P("설정 › 화면에서 바꿀 수 있습니다."),
        )
        DocName.PRIVACY -> listOf(
            DocBlock.H("한눈에 보기"), DocBlock.Ul(listOf("가입 없이 씁니다.", "저장한 번호와 게임, 용지는 이 휴대폰에만 보관합니다.", "복권 QR 사진은 저장하지 않습니다.")),
            DocBlock.H("보관 정보"), DocBlock.Ul(listOf("저장한 용지의 회차·번호·QR 끝 번호·저장 시각·수령 표시", "저장한 번호·게임과 이름, 저장 시각", "테마·글씨 크기·알림 설정")),
            DocBlock.H("연결하는 곳"), DocBlock.Ul(listOf("당첨번호 확인: 동행복권 공식 발표 결과. 결과 알림이나 위젯을 쓰면 추첨 뒤 앱을 닫아도 확인합니다.", "카카오톡: 공유하기를 누를 때만")),
            DocBlock.H("사용하는 권한"), DocBlock.Ul(listOf("카메라: 종이 복권 QR을 읽을 때만", "알림: 직접 켠 알림을 보낼 때만")),
            DocBlock.H("백업 파일"), DocBlock.P("백업 파일은 직접 고른 곳에만 저장됩니다. 저장한 번호와 구매 기록이 들어 있습니다."),
            DocBlock.H("정보 지우기"), DocBlock.P("설정 › 정리에서 번호와 게임, 용지를 각각 지울 수 있습니다. 앱을 삭제하면 모두 지워집니다."),
            DocBlock.Eff(EFFECTIVE),
        )
        DocName.TERMS -> listOf(
            DocBlock.H("판매하지 않습니다"), DocBlock.P("이 앱은 복권을 팔거나 구매를 대신하지 않습니다."),
            DocBlock.H("번호와 확률"), DocBlock.P("뽑은 번호는 당첨 확률을 바꾸지 않습니다.\n1게임의 1등 확률은 814만 5,060분의 1입니다."),
            DocBlock.H("당첨 확인"), DocBlock.P("앱의 결과는 참고용입니다.\n최종 기준은 동행복권 공식 결과와 실물 복권입니다.\n용지를 저장했더라도 실물 복권을 꼭 보관해 주세요."),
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
        License("kotlinx.serialization", "Apache License 2.0", "JetBrains s.r.o.", "저장한 용지와 번호 보관"),
        License("AndroidX WorkManager", "Apache License 2.0", "The Android Open Source Project", "추첨 결과 알림"),
        License("Jetpack Glance", "Apache License 2.0", "The Android Open Source Project", "홈 화면 위젯"),
        License("kotlinx.coroutines", "Apache License 2.0", "JetBrains s.r.o.", "비동기 처리"),
        License("Kakao SDK for Android", "Apache License 2.0", "Kakao Corp.", "카카오톡으로 보내기"),
    )
}
