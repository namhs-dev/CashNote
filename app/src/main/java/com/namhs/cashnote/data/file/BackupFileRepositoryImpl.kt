package com.namhs.cashnote.data.file

import android.content.Context
import androidx.core.net.toUri
import com.namhs.cashnote.domain.model.ReadBackupFileResult
import com.namhs.cashnote.domain.repository.BackupFileRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ContentResolver로 파일 선택창(SAF)이 준 주소에 백업 파일을 쓰고 읽는다 (#124).
 */
class BackupFileRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : BackupFileRepository {
    override suspend fun read(uri: String): ReadBackupFileResult = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri.toUri())
                ?: return@withContext ReadBackupFileResult.Unreadable
            // 사진·동영상처럼 큰 파일을 잘못 골라도 메모리를 다 쓰지 않도록, 한도를 넘으면 더 읽지 않는다
            val bytes = stream.use { it.readAtMost(MAX_BYTES) }
            if (bytes == null) {
                ReadBackupFileResult.TooLarge
            } else {
                ReadBackupFileResult.Success(bytes.toString(Charsets.UTF_8))
            }
        } catch (e: IOException) {
            ReadBackupFileResult.Unreadable
        } catch (e: SecurityException) {
            // 그사이 읽기 권한이 없어졌다
            ReadBackupFileResult.Unreadable
        } catch (e: IllegalArgumentException) {
            // 알 수 없는 주소 형식
            ReadBackupFileResult.Unreadable
        }
    }

    override suspend fun write(uri: String, content: String) = withContext(Dispatchers.IO) {
        // "wt": 기존 파일을 고르면 내용을 비우고 쓴다. 비우지 않으면 더 짧은 내용 뒤에 이전 내용이 남는다
        val stream = context.contentResolver.openOutputStream(uri.toUri(), "wt")
            ?: throw IOException("백업 파일을 열 수 없음")
        stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }

    /**
     * 끝까지 읽어 돌려준다. [limit]바이트를 넘으면 더 읽지 않고 null.
     * InputStream.readNBytes는 API 33부터라 minSdk 26에서 쓸 수 없어 직접 읽는다
     */
    private fun InputStream.readAtMost(limit: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = read(buffer)
            if (read < 0) return output.toByteArray()
            if (output.size() + read > limit) return null
            output.write(buffer, 0, read)
        }
    }

    companion object {
        private const val BUFFER_SIZE = 64 * 1024

        /** 백업 파일로 읽을 최대 크기. 거래 수만 건도 수 MB라 넉넉하다 */
        const val MAX_BYTES = 20 * 1024 * 1024
    }
}
