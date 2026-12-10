package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    /** 전체 카테고리를 구독한다. */
    fun observeCategories(): Flow<List<Category>>

    /** 거래 유형(수입/지출)에 해당하는 카테고리를 구독한다. */
    fun observeCategories(type: TransactionType): Flow<List<Category>>

    /** 카테고리를 같은 유형의 맨 뒤에 추가하고 저장된 id를 반환한다. [Category.id]는 무시한다. */
    suspend fun add(category: Category): Long

    /** id가 같은 카테고리의 이름·아이콘·색상을 바꾼다. 유형과 순서는 그대로 둔다. */
    suspend fun update(category: Category)

    /**
     * 한 유형의 카테고리 전체를 [orderedIds] 순서로 저장한다.
     * 다른 유형의 id가 섞이거나 빠지거나 중복되면 [IllegalArgumentException]을 던지고 아무것도 바꾸지 않는다.
     */
    suspend fun reorder(type: TransactionType, orderedIds: List<Long>)

    /** 카테고리를 지운다. 이 카테고리를 쓰는 거래가 있으면 예외를 던진다. */
    suspend fun delete(category: Category)
}
