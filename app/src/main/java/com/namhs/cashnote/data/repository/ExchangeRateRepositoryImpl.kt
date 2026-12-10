package com.namhs.cashnote.data.repository

import com.namhs.cashnote.data.local.dao.ExchangeRateDao
import com.namhs.cashnote.data.remote.ExchangeRateRemoteDataSource
import com.namhs.cashnote.data.repository.mapper.toDomain
import com.namhs.cashnote.data.repository.mapper.toEntityOrNull
import com.namhs.cashnote.domain.model.ExchangeRate
import com.namhs.cashnote.domain.repository.ExchangeRateRepository
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Room을 유일한 데이터 소스로 두는 환율 Repository.
 *
 * 화면은 [observeExchangeRates]로 Room만 구독하고, 네트워크 결과는 [refresh]에서 Room 갱신에만 쓴다.
 */
class ExchangeRateRepositoryImpl @Inject constructor(
    private val exchangeRateDao: ExchangeRateDao,
    private val remoteDataSource: ExchangeRateRemoteDataSource,
    private val clock: Clock
) : ExchangeRateRepository {
    override fun observeExchangeRates(): Flow<List<ExchangeRate>> =
        exchangeRateDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun refresh() {
        val fetched = remoteDataSource.fetchLatest()
        // 저장된 환율보다 오래된 날짜면 덮어쓰지 않는다. 예약 실행이 실패해 Pages가 며칠 전 JSON에 머물러 있거나,
        // 1.0이 API로 직접 받은 더 최근 환율이 남아 있는 경우 환율이 과거로 돌아가지 않게 한다
        val savedDate = exchangeRateDao.observeAll().first().maxOfOrNull { it.rateDate }
        if (savedDate != null && fetched.date < savedDate) return
        val updatedAt = clock.instant()
        val entities = fetched.rates.mapNotNull { it.toEntityOrNull(fetched.date, updatedAt) }
        // 쓸 수 있는 항목이 하나도 없으면 캐시를 비우지 않는다
        if (entities.isEmpty()) return
        exchangeRateDao.replaceAll(entities)
    }
}
