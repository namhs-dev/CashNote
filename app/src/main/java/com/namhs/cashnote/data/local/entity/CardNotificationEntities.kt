package com.namhs.cashnote.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * 카드 결제 알림으로 감지해 기록을 기다리는 결제 (#130). v10에서 추가했다.
 *
 * 금액·시각·카드사·출처만 둔다. 알림 원문·가맹점·카드번호는 저장하지 않는다.
 * 앱 백업 파일에는 넣지 않는다(잠깐 쓰는 데이터라 복원하면 중복 기록 위험만 생긴다).
 * 카드사·출처는 enum 이름(CardCompany, CardNotificationSource)을 그대로 저장한다.
 */
@Entity(
    tableName = "card_payment_pending",
    // 같은 카드사·금액의 최근 결제를 찾아 중복을 가린다
    indices = [Index(value = ["card_company", "amount", "posted_at"])]
)
data class CardPaymentPendingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "card_company")
    val cardCompany: String,
    val amount: Long,
    /** 알림이 온 시각 */
    @ColumnInfo(name = "posted_at")
    val postedAt: Instant,
    val source: String
)

/**
 * 카드 결제 취소 알림 안내 (#130). v10에서 추가했다. 금액·시각만 둔다.
 * 사용자가 홈에서 닫을 때까지 남는다. 앱 백업 파일에는 넣지 않는다.
 */
@Entity(tableName = "card_cancel_notices")
data class CardCancelNoticeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Long,
    @ColumnInfo(name = "posted_at")
    val postedAt: Instant
)
