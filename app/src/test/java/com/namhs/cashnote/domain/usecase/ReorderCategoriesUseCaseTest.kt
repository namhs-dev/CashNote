package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.testing.FakeCategoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReorderCategoriesUseCaseTest {
    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFFF8A65)
    private val etc = Category(7, "기타 지출", TransactionType.EXPENSE, "etc", 0xFF90A4AE)
    private val salary = Category(8, "급여", TransactionType.INCOME, "salary", 0xFF81C784)
    private val travel = Category(11, "여행", TransactionType.EXPENSE, "etc", 0xFF4FC3F7)

    private val repository = FakeCategoryRepository(listOf(food, etc, salary, travel))
    private val reorderCategories = ReorderCategoriesUseCase(repository)

    @Test
    fun savesGivenOrderForType() = runTest {
        reorderCategories(TransactionType.EXPENSE, listOf(travel.id, food.id, etc.id))

        assertEquals(
            listOf(travel, food, etc),
            repository.observeCategories(TransactionType.EXPENSE).first()
        )
        assertEquals(listOf(salary), repository.observeCategories(TransactionType.INCOME).first())
    }

    @Test
    fun otherTypeId_throwsAndKeepsOrder() = runTest {
        // 수입(급여)의 id가 섞여 있다
        val mixed = listOf(travel.id, salary.id, food.id, etc.id)

        val result = runCatching { reorderCategories(TransactionType.EXPENSE, mixed) }

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals(listOf(food, etc, salary, travel), repository.categories.value)
    }
}
