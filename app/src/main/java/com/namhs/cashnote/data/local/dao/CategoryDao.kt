package com.namhs.cashnote.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    /**
     * 전체 카테고리를 정렬 순서(같으면 id) 순으로 구독한다.
     * 정렬 순서는 유형 안에서만 의미가 있으므로, 화면 목록은 [observeByType]을 쓴다.
     */
    @Query("SELECT * FROM categories ORDER BY sort_order, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    /** 거래 유형(수입/지출)에 해당하는 카테고리를 정렬 순서(같으면 id) 순으로 구독한다. */
    @Query("SELECT * FROM categories WHERE type = :type ORDER BY sort_order, id")
    fun observeByType(type: TransactionType): Flow<List<CategoryEntity>>

    /** 새 카테고리를 [CategoryEntity.sortOrder] 그대로 넣고 만들어진 id를 반환한다. */
    @Insert
    suspend fun insert(category: CategoryEntity): Long

    /** 이 유형의 맨 뒤 정렬 순서. 카테고리가 없으면 0 */
    @Query("SELECT COALESCE(MAX(sort_order) + 1, 0) FROM categories WHERE type = :type")
    suspend fun nextSortOrder(type: TransactionType): Int

    /** 새 카테고리를 같은 유형의 맨 뒤에 넣고 만들어진 id를 반환한다. */
    @Transaction
    suspend fun insertAtEnd(category: CategoryEntity): Long =
        insert(category.copy(sortOrder = nextSortOrder(category.type)))

    /**
     * 이름·아이콘·색상만 바꾼다.
     * 엔티티 전체를 덮어쓰면 도메인에 없는 정렬 순서가 초기화되므로 컬럼을 지정해 바꾼다.
     * 유형은 이미 이 카테고리를 쓰는 거래와 어긋나므로 바꾸지 않는다.
     */
    @Query("UPDATE categories SET name = :name, icon = :icon, color = :color WHERE id = :id")
    suspend fun updateDetails(id: Long, name: String, icon: String, color: Long)

    @Query("SELECT id FROM categories WHERE type = :type")
    suspend fun idsByType(type: TransactionType): List<Long>

    @Query("UPDATE categories SET sort_order = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    /**
     * 한 유형의 카테고리 전체를 [orderedIds] 순서로 저장한다. 정렬 순서는 0, 1, 2…로 다시 매긴다.
     *
     * 다른 유형의 id가 섞이거나, 빠지거나, 중복되면 화면의 목록이 DB와 어긋난 것이므로
     * [IllegalArgumentException]을 던지고 아무것도 바꾸지 않는다(트랜잭션 롤백).
     */
    @Transaction
    suspend fun reorder(type: TransactionType, orderedIds: List<Long>) {
        require(
            orderedIds.size == orderedIds.toSet().size &&
                orderedIds.toSet() == idsByType(type).toSet()
        ) { "$type 카테고리 전체의 id를 한 번씩 넘겨야 한다: $orderedIds" }
        orderedIds.forEachIndexed { index, id -> updateSortOrder(id, index) }
    }

    /** 카테고리를 지운다. 이 카테고리를 쓰는 거래가 있으면 외래 키(RESTRICT) 때문에 예외가 난다. */
    @Delete
    suspend fun delete(category: CategoryEntity)
}
