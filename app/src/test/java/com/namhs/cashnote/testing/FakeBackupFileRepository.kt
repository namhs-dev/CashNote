package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.ReadBackupFileResult
import com.namhs.cashnote.domain.repository.BackupFileRepository

/**
 * 주소별 파일 내용을 메모리에 두는 가짜 백업 파일 Repository.
 *
 * [readResult]를 정하면 읽기가 그 결과를 돌려주고, [writeFailure]가 있으면 쓰기가 그 예외를 던진다.
 */
class FakeBackupFileRepository : BackupFileRepository {
    /** 주소 → 쓴 내용 */
    val files = mutableMapOf<String, String>()

    /** 읽은 주소 기록 */
    val readUris = mutableListOf<String>()

    var readResult: ReadBackupFileResult? = null

    var writeFailure: Exception? = null

    override suspend fun read(uri: String): ReadBackupFileResult {
        readUris += uri
        readResult?.let { return it }
        return files[uri]?.let { ReadBackupFileResult.Success(it) }
            ?: ReadBackupFileResult.Unreadable
    }

    override suspend fun write(uri: String, content: String) {
        writeFailure?.let { throw it }
        files[uri] = content
    }
}
