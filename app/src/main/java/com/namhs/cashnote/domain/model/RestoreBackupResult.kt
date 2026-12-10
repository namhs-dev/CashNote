package com.namhs.cashnote.domain.model

/**
 * 백업 파일로 복원한 결과. 화면이 경우마다 다른 안내를 보여 줄 수 있게 나눈다.
 *
 * [Restored]가 아니면 [Failed]를 빼고는 기존 데이터를 건드리지 않았다.
 */
sealed interface RestoreBackupResult {
    /** 기존 데이터를 백업 내용으로 바꿨다 */
    data class Restored(val transactionCount: Int, val categoryCount: Int) : RestoreBackupResult

    /** JSON이 아니거나 이 앱의 백업 파일이 아니다 */
    data object NotBackupFile : RestoreBackupResult

    /** 더 새 버전의 앱이 만든 파일이다. 앱을 업데이트한 뒤 다시 시도해야 한다 */
    data object NewerFormat : RestoreBackupResult

    /** 이 앱의 백업 파일이지만 내용이 맞지 않는다(없는 카테고리 참조, 값 형식 오류 등) */
    data object InvalidData : RestoreBackupResult

    /**
     * 검증은 통과했지만 저장하다 실패했다.
     * DB 교체가 실패했으면 기존 데이터가 그대로이고, 그 뒤 설정 저장이 실패했으면 거래 데이터는 이미 바뀌었다.
     */
    data object Failed : RestoreBackupResult
}
