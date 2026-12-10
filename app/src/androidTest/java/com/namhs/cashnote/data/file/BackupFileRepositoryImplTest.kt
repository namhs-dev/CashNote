package com.namhs.cashnote.data.file

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.namhs.cashnote.domain.model.ReadBackupFileResult
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 실제 ContentResolver로 쓰고 읽는다. 파일 선택창 대신 앱 캐시 폴더의 file:// 주소를 쓴다.
 */
@RunWith(AndroidJUnit4::class)
class BackupFileRepositoryImplTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = BackupFileRepositoryImpl(context)
    private val file = File(context.cacheDir, "backup-file-test.json")
    private val uri = Uri.fromFile(file).toString()

    @After
    fun tearDown() {
        file.delete()
    }

    @Test
    fun writeThenRead_returnsSameContent() = runBlocking {
        val content = """{"app":"pocketjangbu","memo":"커피 "아아"\n🙂"}"""

        repository.write(uri, content)

        assertEquals(ReadBackupFileResult.Success(content), repository.read(uri))
    }

    @Test
    fun write_overwritesLongerContent() = runBlocking {
        repository.write(uri, "0123456789".repeat(100))

        repository.write(uri, "{}")

        // 이전 내용이 뒤에 남지 않는다("wt")
        assertEquals(ReadBackupFileResult.Success("{}"), repository.read(uri))
    }

    @Test
    fun read_overLimit_isTooLarge() = runBlocking {
        file.outputStream().use { output ->
            val chunk = ByteArray(1024 * 1024)
            repeat(BackupFileRepositoryImpl.MAX_BYTES / chunk.size) { output.write(chunk) }
            output.write(1)
        }

        assertEquals(ReadBackupFileResult.TooLarge, repository.read(uri))
    }

    @Test
    fun read_exactlyLimit_isSuccess() = runBlocking {
        file.outputStream().use { output ->
            val chunk = ByteArray(1024 * 1024) { 'a'.code.toByte() }
            repeat(BackupFileRepositoryImpl.MAX_BYTES / chunk.size) { output.write(chunk) }
        }

        val result = repository.read(uri)

        assertEquals(
            BackupFileRepositoryImpl.MAX_BYTES,
            (result as ReadBackupFileResult.Success).content.length
        )
    }

    @Test
    fun read_missingFile_isUnreadable() = runBlocking {
        assertEquals(ReadBackupFileResult.Unreadable, repository.read(uri))
    }
}
