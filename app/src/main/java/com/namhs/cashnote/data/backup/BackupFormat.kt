package com.namhs.cashnote.data.backup

import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.repository.mapper.keepCompleteInstallments
import com.namhs.cashnote.data.repository.mapper.toBackupDto
import com.namhs.cashnote.data.repository.mapper.toBackupSettings
import com.namhs.cashnote.data.repository.mapper.toEntity
import com.namhs.cashnote.domain.model.InstallmentCalculator
import com.namhs.cashnote.domain.model.TransactionType
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * 백업 파일(JSON)을 만들고 읽는다 (#124). Android에 의존하지 않는 순수 함수라 JVM 단위 테스트로 검증한다.
 *
 * 읽을 때는 검증까지 모두 끝낸 뒤에만 [BackupDecodeResult.Success]를 돌려준다.
 * 그래서 복원하는 쪽은 결과가 Success일 때만 기존 데이터를 지우면 된다.
 */
object BackupFormat {
    /** 이 앱의 백업 파일임을 나타내는 값. 다른 JSON이 복원되지 않게 한다 */
    const val APP_ID = "pocketjangbu"

    /** 이 앱이 쓰고 읽을 수 있는 가장 새 형식 버전. DB 스키마 버전과 따로 올린다 */
    const val CURRENT_VERSION = 1

    private val json = Json {
        // 나중 버전이 추가한 필드가 있어도 읽는다
        ignoreUnknownKeys = true
        // 기본값과 같은 값(빈 메모 등)도 빠짐없이 쓴다
        encodeDefaults = true
    }

    fun encode(
        content: BackupContent,
        appVersionName: String,
        appVersionCode: Int,
        databaseVersion: Int,
        createdAt: Instant
    ): String = json.encodeToString(
        BackupFileV1Dto.serializer(),
        BackupFileV1Dto(
            app = APP_ID,
            formatVersion = CURRENT_VERSION,
            appVersionName = appVersionName,
            appVersionCode = appVersionCode,
            databaseVersion = databaseVersion,
            createdAt = createdAt.toString(),
            settings = content.settings.toBackupDto(),
            categories = content.categories.map { it.toBackupDto() },
            transactions = content.transactions.map { it.toBackupDto() },
            budgets = content.budgets.map { it.toBackupDto() },
            recurringTransactions = content.recurringTransactions.map { it.toBackupDto() },
            recurringPendingPayments = content.recurringPendingPayments.map { it.toBackupDto() },
            installments = content.installments.map { it.toBackupDto() }
        )
    )

    /**
     * 백업 파일을 읽고 검증한다. 예외를 던지지 않고 결과로 돌려준다.
     *
     * 형식 버전별로 읽는 곳은 여기 한 곳이다. 형식 2가 생기면 1을 읽어 2로 바꾸는 단계를 when에 더한다.
     */
    fun decode(text: String): BackupDecodeResult {
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (e: SerializationException) {
            null
        } ?: return BackupDecodeResult.NotBackupFile

        val app = (root["app"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (app != APP_ID) return BackupDecodeResult.NotBackupFile
        val version = (root["formatVersion"] as? JsonPrimitive)?.intOrNull
            ?: return BackupDecodeResult.NotBackupFile
        if (version > CURRENT_VERSION) return BackupDecodeResult.NewerFormat(version)

        val (content, createdAt) = try {
            when (version) {
                1 -> json.decodeFromJsonElement(BackupFileV1Dto.serializer(), root)
                    .let { it.toContent() to it.createdAt.toInstantOrNull() }

                else -> return BackupDecodeResult.NotBackupFile
            }
        } catch (e: IllegalArgumentException) {
            // SerializationException(필드 누락·타입 오류), 숫자 형식, 모르는 거래 유형
            return BackupDecodeResult.InvalidData("값 형식 오류: ${e.message}")
        } catch (e: DateTimeParseException) {
            return BackupDecodeResult.InvalidData("날짜 형식 오류: ${e.parsedString}")
        }

        return validate(content)?.let { BackupDecodeResult.InvalidData(it) }
            ?: BackupDecodeResult.Success(content.keepCompleteInstallments(), createdAt)
    }

    /** 만든 시각은 참고용이라 없거나 형식이 틀려도 복원을 막지 않고 null로 둔다 */
    private fun String.toInstantOrNull(): Instant? = try {
        Instant.parse(this)
    } catch (e: DateTimeParseException) {
        null
    }

    private fun BackupFileV1Dto.toContent() = BackupContent(
        categories = categories.map { it.toEntity() },
        transactions = transactions.map { it.toEntity() },
        budgets = budgets.map { it.toEntity() },
        settings = settings.toBackupSettings(),
        recurringTransactions = recurringTransactions.map { it.toEntity() },
        recurringPendingPayments = recurringPendingPayments.map { it.toEntity() },
        installments = installments.map { it.toEntity() }
    )

    /** DB에 넣기 전에 확인할 수 있는 문제를 찾는다. 문제가 없으면 null */
    internal fun validate(content: BackupContent): String? {
        content.categories.map { it.id }.firstDuplicate()?.let { return "카테고리 id 중복: $it" }
        content.transactions.map { it.id }.firstDuplicate()?.let { return "거래 id 중복: $it" }
        content.budgets.map { it.startMonth }.firstDuplicate()?.let { return "예산 월 중복: $it" }
        content.recurringTransactions.map { it.id }.firstDuplicate()
            ?.let { return "반복 거래 id 중복: $it" }
        content.installments.map { it.id }.firstDuplicate()?.let { return "할부 id 중복: $it" }
        content.installments.forEach { installment ->
            if (installment.months !in
                InstallmentCalculator.MIN_MONTHS..InstallmentCalculator.MAX_MONTHS
            ) {
                return "할부 ${installment.id}의 개월 수(${installment.months})가 범위를 벗어남"
            }
        }

        val categoryById = content.categories.associateBy { it.id }
        content.transactions.forEach { transaction ->
            checkCategory(
                label = "거래 ${transaction.id}",
                categoryId = transaction.categoryId,
                type = transaction.type,
                categoryById = categoryById
            )?.let { return it }
        }
        content.recurringTransactions.forEach { recurring ->
            val label = "반복 거래 ${recurring.id}"
            if (recurring.dayOfMonth !in 1..31) {
                return "${label}의 결제일(${recurring.dayOfMonth})이 1~31이 아님"
            }
            checkCategory(label, recurring.categoryId, recurring.type, categoryById)
                ?.let { return it }
        }
        // 대기는 반복 거래 id를 그대로 가리키므로, 백업 안의 반복 거래여야 엉뚱한 반복 거래에 붙지 않는다
        val recurringIds = content.recurringTransactions.map { it.id }.toSet()
        content.recurringPendingPayments.forEach { pending ->
            if (pending.recurringId !in recurringIds) {
                return "입력 대기(${pending.dueDate})의 반복 거래 ${pending.recurringId}가 없음"
            }
        }
        content.recurringPendingPayments.map { it.recurringId to it.dueDate }.firstDuplicate()
            ?.let { return "입력 대기 중복: $it" }
        return null
    }

    /** 카테고리가 있고 유형이 같은지 확인한다. 문제가 없으면 null */
    private fun checkCategory(
        label: String,
        categoryId: Long,
        type: TransactionType,
        categoryById: Map<Long, CategoryEntity>
    ): String? {
        val category = categoryById[categoryId] ?: return "${label}의 카테고리 ${categoryId}가 없음"
        if (category.type != type) {
            return "${label}의 유형($type)이 카테고리 유형(${category.type})과 다름"
        }
        return null
    }

    private fun <T> List<T>.firstDuplicate(): T? {
        val seen = HashSet<T>()
        return firstOrNull { !seen.add(it) }
    }
}

/** 백업 파일을 읽은 결과 */
sealed interface BackupDecodeResult {
    /**
     * 검증까지 통과했다. 이 내용으로 복원해도 된다.
     * [createdAt]은 파일을 만든 시각이며, 없거나 형식이 틀리면 null이다
     */
    data class Success(val content: BackupContent, val createdAt: Instant? = null) :
        BackupDecodeResult

    /** JSON이 아니거나 이 앱의 백업 파일이 아니다 */
    data object NotBackupFile : BackupDecodeResult

    /** 이 앱보다 새 버전이 만든 형식이다. 앱을 업데이트해야 읽을 수 있다 */
    data class NewerFormat(val formatVersion: Int) : BackupDecodeResult

    /** 이 앱의 백업 파일이지만 내용이 맞지 않는다. [reason]은 로그·테스트용이며 화면에 보이지 않는다 */
    data class InvalidData(val reason: String) : BackupDecodeResult
}
