package com.namhs.cashnote.data.local.dao

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.namhs.cashnote.data.local.database.CashNoteDatabase
import com.namhs.cashnote.data.local.database.DefaultCategories
import com.namhs.cashnote.data.local.database.DefaultCategoryCallback
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryDaoTest {
    private lateinit var database: CashNoteDatabase
    private lateinit var dao: CategoryDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, CashNoteDatabase::class.java)
            .addCallback(DefaultCategoryCallback())
            .build()
        dao = database.categoryDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    // 기본 카테고리 (DefaultCategoryCallback)

    @Test
    fun onCreate_insertsDefaultCategories() = runBlocking {
        // 콜백이 SQL로 넣은 값이 Entity로 그대로 읽히는지(type·color 저장 형식 포함) 확인
        assertEquals(DefaultCategories.all, dao.observeAll().first())
    }

    @Test
    fun onCreate_householdComesBeforeEtcExpense() = runBlocking {
        val names = dao.observeByType(TransactionType.EXPENSE).first().map { it.name }

        assertEquals(
            listOf("식비", "교통", "쇼핑", "주거·통신", "의료·건강", "문화·여가", "생활용품", "기타 지출"),
            names
        )
    }

    @Test
    fun observeByType_returnsOnlyMatchingType() = runBlocking {
        val expense = dao.observeByType(TransactionType.EXPENSE).first()
        val income = dao.observeByType(TransactionType.INCOME).first()

        assertEquals(8, expense.size)
        assertTrue(expense.all { it.type == TransactionType.EXPENSE })
        assertEquals(3, income.size)
        assertTrue(income.all { it.type == TransactionType.INCOME })
    }

    // 정렬 순서

    @Test
    fun observeByType_followsSortOrder() = runBlocking {
        // 기타 지출(7)을 맨 앞으로, 식비(1)를 맨 뒤로
        setSortOrder(id = 7, sortOrder = 0)
        setSortOrder(id = 1, sortOrder = 100)

        val ids = dao.observeByType(TransactionType.EXPENSE).first().map { it.id }

        assertEquals(listOf(7L, 2L, 3L, 4L, 5L, 6L, 11L, 1L), ids)
    }

    @Test
    fun observeAll_sameSortOrder_ordersById() = runBlocking {
        // 교통(2)과 급여(8)를 식비(1)와 같은 순서로 두면 셋은 id 순으로 나온다
        setSortOrder(id = 8, sortOrder = 1)
        setSortOrder(id = 2, sortOrder = 1)

        val ids = dao.observeAll().first().map { it.id }

        assertEquals(listOf(1L, 2L, 8L, 3L, 4L, 5L, 6L, 11L, 7L, 9L, 10L), ids)
    }

    @Test
    fun insertAtEnd_goesToEndOfSameType() = runBlocking {
        val id = dao.insertAtEnd(travelCategory())

        val expense = dao.observeByType(TransactionType.EXPENSE).first()
        assertEquals(id, expense.last().id)
        // 기본 지출의 마지막(기타 지출, 정렬 순서 8) 다음 값
        assertEquals(9, expense.last().sortOrder)
        assertEquals(
            listOf(8L, 9L, 10L),
            dao.observeByType(TransactionType.INCOME).first().map { it.id }
        )
    }

    @Test
    fun updateDetails_keepsSortOrder() = runBlocking {
        setSortOrder(id = 7, sortOrder = 0)

        dao.updateDetails(id = 7, name = "기타", icon = "etc", color = 0xFF000000)

        val first = dao.observeByType(TransactionType.EXPENSE).first().first()
        assertEquals(7L, first.id)
        assertEquals("기타", first.name)
        assertEquals(0xFF000000, first.color)
        assertEquals(0, first.sortOrder)
    }

    @Test
    fun reorder_savesOrder() = runBlocking {
        val travel = dao.insertAtEnd(travelCategory())
        val newOrder = listOf(travel, 1L, 2L, 3L, 4L, 5L, 6L, 11L, 7L)

        dao.reorder(TransactionType.EXPENSE, newOrder)

        val expense = dao.observeByType(TransactionType.EXPENSE).first()
        assertEquals(newOrder, expense.map { it.id })
        assertEquals((0..8).toList(), expense.map { it.sortOrder })
        // 다른 유형은 그대로
        assertEquals(
            listOf(8, 9, 10),
            dao.observeByType(TransactionType.INCOME).first().map { it.sortOrder }
        )
    }

    @Test
    fun reorder_invalidIds_throwsAndKeepsOrder() = runBlocking {
        val before = dao.observeAll().first()
        val invalidLists = listOf(
            // 수입(8)이 섞임
            listOf(7L, 1L, 2L, 3L, 4L, 5L, 6L, 11L, 8L),
            // 6이 빠짐
            listOf(7L, 1L, 2L, 3L, 4L, 5L, 11L),
            // 1이 중복
            listOf(7L, 1L, 1L, 2L, 3L, 4L, 5L, 6L, 11L)
        )

        invalidLists.forEach { ids ->
            val result = runCatching { dao.reorder(TransactionType.EXPENSE, ids) }
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        }

        assertEquals(before, dao.observeAll().first())
    }

    /** 사용자가 새로 만드는 지출 카테고리. 정렬 순서는 insertAtEnd가 정한다 */
    private fun travelCategory() = CategoryEntity(
        name = "여행",
        type = TransactionType.EXPENSE,
        icon = "etc",
        color = 0xFF4FC3F7
    )

    private fun setSortOrder(id: Long, sortOrder: Int) {
        database.openHelper.writableDatabase
            .execSQL("UPDATE categories SET sort_order = $sortOrder WHERE id = $id")
    }

    // 외래 키 RESTRICT

    @Test(expected = SQLiteConstraintException::class)
    fun deleteCategory_referencedByTransaction_fails() {
        runBlocking {
            database.transactionDao().insert(transactionWithCategory(1))
        }

        // DAO에 카테고리 삭제 메서드가 없어 SQL로 직접 시도한다.
        deleteCategory(1)
    }

    @Test
    fun deleteCategory_notReferenced_succeeds() = runBlocking {
        database.transactionDao().insert(transactionWithCategory(1))

        deleteCategory(10)

        val ids = dao.observeAll().first().map { it.id }
        // 정렬 순서대로: 생활용품(11)은 기타 지출(7) 앞
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L, 11L, 7L, 8L, 9L), ids)
    }

    private fun deleteCategory(id: Long) {
        database.openHelper.writableDatabase.execSQL("DELETE FROM categories WHERE id = $id")
    }

    private fun transactionWithCategory(categoryId: Long) = TransactionEntity(
        amount = 12_500,
        type = TransactionType.EXPENSE,
        categoryId = categoryId,
        memo = "점심",
        date = LocalDate.of(2026, 11, 9),
        createdAt = Instant.parse("2026-11-09T03:00:00Z")
    )
}
