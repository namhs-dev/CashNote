package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.BackupFile
import com.namhs.cashnote.domain.model.InspectBackupResult
import com.namhs.cashnote.domain.model.RestoreBackupResult

/**
 * 전체 데이터(거래·카테고리·예산·설정 일부)를 백업 파일 내용으로 만들고, 그 내용으로 복원한다.
 *
 * 파일 읽기·쓰기(위치 선택)는 하지 않고 내용(문자열)만 다룬다.
 */
interface BackupRepository {
    /** 지금 데이터로 백업 파일 내용을 만든다 */
    suspend fun createBackup(): BackupFile

    /** [content]를 데이터를 바꾸지 않고 검증만 해, 복원 전에 보여 줄 요약을 돌려준다 */
    suspend fun inspectBackup(content: String): InspectBackupResult

    /**
     * [content]를 검증하고, 통과하면 기존 데이터를 지우고 그 내용으로 바꾼다(병합하지 않음).
     * 예외를 던지지 않고 결과로 돌려준다.
     */
    suspend fun restoreBackup(content: String): RestoreBackupResult
}
