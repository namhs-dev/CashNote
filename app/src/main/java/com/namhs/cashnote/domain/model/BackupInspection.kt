package com.namhs.cashnote.domain.model

import java.time.Instant

/** 복원 전에 보여 줄 백업 파일 요약 */
data class BackupSummary(
    /** 백업을 만든 시각. 파일에 없거나 형식이 틀리면 null */
    val createdAt: Instant?,
    val transactionCount: Int,
    val categoryCount: Int
)

/**
 * 백업 파일 내용을 데이터를 바꾸지 않고 검증만 한 결과.
 *
 * [Valid]일 때만 복원 확인을 묻는다. 실패 종류는 [RestoreBackupResult]와 같다.
 */
sealed interface InspectBackupResult {
    data class Valid(val summary: BackupSummary) : InspectBackupResult

    /** JSON이 아니거나 이 앱의 백업 파일이 아니다 */
    data object NotBackupFile : InspectBackupResult

    /** 더 새 버전의 앱이 만든 파일이다 */
    data object NewerFormat : InspectBackupResult

    /** 이 앱의 백업 파일이지만 내용이 맞지 않는다 */
    data object InvalidData : InspectBackupResult
}

/** 사용자가 고른 파일을 읽은 결과 */
sealed interface ReadBackupFileResult {
    data class Success(val content: String) : ReadBackupFileResult

    /** 백업 파일로 보기에는 너무 크다(사진·동영상을 잘못 고른 경우 등). 끝까지 읽지 않는다 */
    data object TooLarge : ReadBackupFileResult

    /** 파일을 열거나 읽지 못했다(권한이 없어졌거나 지워진 파일 등) */
    data object Unreadable : ReadBackupFileResult
}
