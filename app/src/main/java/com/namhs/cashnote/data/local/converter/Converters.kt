package com.namhs.cashnote.data.local.converter

import androidx.room.TypeConverter
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/**
 * Room이 직접 저장하지 못하는 타입을 변환한다.
 *
 * - LocalDate: epochDay(1970-01-01부터의 일 수) Long
 * - Instant: epoch millis Long (밀리초 미만은 버린다)
 * - TransactionType: enum 이름 String
 * - PaymentMethod: enum 이름 String. 모르는 이름은 OTHER
 * - YearMonth: epoch month(year × 12 + month − 1) Int. 크기 비교가 곧 월 순서다
 * - BigDecimal: 지수 표기 없는 문자열(toPlainString). 소수 자릿수까지 그대로 보존한다
 */
class Converters {
    @TypeConverter
    fun fromBigDecimal(value: BigDecimal): String = value.toPlainString()

    @TypeConverter
    fun toBigDecimal(value: String): BigDecimal = BigDecimal(value)

    @TypeConverter
    fun fromLocalDate(date: LocalDate): Long = date.toEpochDay()

    @TypeConverter
    fun toLocalDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    @TypeConverter
    fun fromInstant(instant: Instant): Long = instant.toEpochMilli()

    @TypeConverter
    fun toInstant(epochMilli: Long): Instant = Instant.ofEpochMilli(epochMilli)

    @TypeConverter
    fun fromTransactionType(type: TransactionType): String = type.name

    @TypeConverter
    fun toTransactionType(name: String): TransactionType = TransactionType.valueOf(name)

    @TypeConverter
    fun fromPaymentMethod(method: PaymentMethod): String = method.name

    /**
     * 모르는 이름이면 [PaymentMethod.OTHER]로 읽는다.
     * 나중 버전에서 추가한 결제수단이 저장된 데이터를 예전 버전이 읽어도(자동 백업 복원 등) 앱이 죽지 않게 한다.
     * 1.0은 valueOf를 써서 모르는 이름에 예외가 났다
     */
    @TypeConverter
    fun toPaymentMethod(name: String): PaymentMethod =
        PaymentMethod.entries.firstOrNull { it.name == name } ?: PaymentMethod.OTHER

    @TypeConverter
    fun fromYearMonth(month: YearMonth): Int = month.year * 12 + month.monthValue - 1

    @TypeConverter
    fun toYearMonth(epochMonth: Int): YearMonth =
        YearMonth.of(Math.floorDiv(epochMonth, 12), Math.floorMod(epochMonth, 12) + 1)
}
