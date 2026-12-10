package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.ReadBackupFileResult

/**
 * 사용자가 파일 선택창에서 고른 위치(기기, 구글 드라이브 등)에 백업 파일을 쓰고 읽는다.
 *
 * 위치는 content:// 주소를 문자열로 받는다. domain이 Android Uri에 의존하지 않게 하기 위해서다.
 */
interface BackupFileRepository {
    /** [uri]의 내용을 UTF-8 문자열로 읽는다. 예외를 던지지 않고 결과로 돌려준다 */
    suspend fun read(uri: String): ReadBackupFileResult

    /** [content]를 [uri]에 UTF-8로 쓴다. 이미 내용이 있으면 덮어쓴다. 실패하면 예외를 던진다 */
    suspend fun write(uri: String, content: String)
}
