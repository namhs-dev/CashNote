package com.namhs.cashnote.data.repository

import com.namhs.cashnote.data.local.dao.CardNotificationDao
import com.namhs.cashnote.data.local.entity.CardCancelNoticeEntity
import com.namhs.cashnote.data.local.entity.CardPaymentPendingEntity
import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 카드 결제 대기·취소 안내 저장과 enum 이름 변환 (#130) */
class CardPaymentRepositoryImplTest {
    private val dao = FakeCardNotificationDao()
    private val repository = CardPaymentRepositoryImpl(dao)
    private val postedAt = Instant.parse("2026-12-15T03:34:00Z")

    @Test
    fun addPending_storesEnumNames() = runBlocking {
        repository.addPending(
            PendingCardPayment(
                company = CardCompany.SAMSUNG,
                amount = 12_000,
                postedAt = postedAt,
                source = CardNotificationSource.KAKAO_TALK
            )
        )

        assertEquals(
            listOf(CardPaymentPendingEntity(0, "SAMSUNG", 12_000, postedAt, "KAKAO_TALK")),
            dao.pending.value
        )
    }

    @Test
    fun observePending_mapsUnknownNamesToNull() = runBlocking {
        dao.pending.value = listOf(
            CardPaymentPendingEntity(1, "HYUNDAI", 45_000, postedAt, "CARD_APP"),
            CardPaymentPendingEntity(2, "GONE_CARD", 8_000, postedAt, "GONE_SOURCE")
        )

        val list = repository.observePending().first()

        assertEquals(
            PendingCardPayment(
                1,
                CardCompany.HYUNDAI,
                45_000,
                postedAt,
                CardNotificationSource.CARD_APP
            ),
            list[0]
        )
        assertNull(list[1].company)
        assertNull(list[1].source)
    }

    @Test
    fun hasPendingFromOtherSource_passesNames() = runBlocking {
        dao.exists = true

        val result = repository.hasPendingFromOtherSource(
            CardCompany.KB,
            8_500,
            CardNotificationSource.SMS,
            postedAt.minusSeconds(180),
            postedAt.plusSeconds(180)
        )

        assertEquals(true, result)
        assertEquals(
            listOf("KB", 8_500L, "SMS", postedAt.minusSeconds(180), postedAt.plusSeconds(180)),
            dao.lastExistsArgs
        )
    }

    @Test
    fun cancelNotice_roundTrips() = runBlocking {
        repository.addCancelNotice(CardCancelNotice(amount = 12_000, postedAt = postedAt))

        assertEquals(
            listOf(CardCancelNotice(0, 12_000, postedAt)),
            repository.observeCancelNotices().first()
        )
    }
}

/** 넣은 행을 메모리에 두는 가짜 DAO */
private class FakeCardNotificationDao : CardNotificationDao {
    val pending = MutableStateFlow<List<CardPaymentPendingEntity>>(emptyList())
    private val notices = MutableStateFlow<List<CardCancelNoticeEntity>>(emptyList())
    var exists = false
    var lastExistsArgs: List<Any>? = null

    override suspend fun insertPending(payment: CardPaymentPendingEntity): Long {
        pending.value += payment
        return pending.value.size.toLong()
    }

    override fun observePending(): Flow<List<CardPaymentPendingEntity>> = pending

    override suspend fun existsFromOtherSource(
        cardCompany: String,
        amount: Long,
        source: String,
        from: Instant,
        to: Instant
    ): Boolean {
        lastExistsArgs = listOf(cardCompany, amount, source, from, to)
        return exists
    }

    override suspend fun insertCancelNotice(notice: CardCancelNoticeEntity): Long {
        notices.value += notice
        return notices.value.size.toLong()
    }

    override fun observeCancelNotices(): Flow<List<CardCancelNoticeEntity>> = notices
}
