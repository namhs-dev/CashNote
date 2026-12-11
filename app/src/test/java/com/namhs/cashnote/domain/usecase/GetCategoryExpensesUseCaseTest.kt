package com.namhs.cashnote.domain.usecase

import app.cash.turbine.test
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.CategoryExpense
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.testing.FakeCategoryRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetCategoryExpensesUseCaseTest {
    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
    private val transport = Category(2, "교통", TransactionType.EXPENSE, "transport", 0xFF64B5F6)
    private val salary = Category(3, "급여", TransactionType.INCOME, "salary", 0xFF81C784)

    private val november = StatisticsPeriod.Month(YearMonth.of(2026, 11))

    @Test
    fun invoke_calculatesRatioOfEachCategory() = runTest {
        val useCase = useCase(
            transaction(id = 1, category = food, amount = 30_000),
            transaction(id = 2, category = food, amount = 45_000),
            transaction(id = 3, category = transport, amount = 25_000)
        )

        useCase(november).test {
            assertEquals(
                listOf(
                    CategoryExpense(food, amount = 75_000, ratio = 0.75f, percent = 75),
                    CategoryExpense(transport, amount = 25_000, ratio = 0.25f, percent = 25)
                ),
                awaitItem()
            )
        }
    }

    @Test
    fun invoke_percentsSumTo100() = runTest {
        // 62.5% / 37.5%: 항목마다 반올림하면 63 + 38 = 101이 되던 경우 (#174)
        val useCase = useCase(
            transaction(id = 1, category = food, amount = 5_000),
            transaction(id = 2, category = transport, amount = 3_000)
        )

        useCase(november).test {
            val expenses = awaitItem()
            assertEquals(listOf(63, 37), expenses.map { it.percent })
            // 차트 각도용 비율은 반올림하지 않은 정확한 값이다
            assertEquals(listOf(0.625f, 0.375f), expenses.map { it.ratio })
        }
    }

    @Test
    fun invoke_ratiosSumToOne() = runTest {
        // 1/3처럼 나누어떨어지지 않는 비율이어도 합은 1에 가깝다
        val useCase = useCase(
            transaction(id = 1, category = food, amount = 10_000),
            transaction(id = 2, category = transport, amount = 20_000)
        )

        useCase(november).test {
            assertEquals(1f, awaitItem().sumOf { it.ratio.toDouble() }.toFloat(), 0.0001f)
        }
    }

    @Test
    fun invoke_sortsByAmountDescending() = runTest {
        val useCase = useCase(
            transaction(id = 1, category = food, amount = 5_000),
            transaction(id = 2, category = transport, amount = 50_000)
        )

        useCase(november).test {
            assertEquals(listOf(transport, food), awaitItem().map { it.category })
        }
    }

    @Test
    fun invoke_excludesIncome() = runTest {
        val useCase = useCase(
            transaction(id = 1, category = food, amount = 10_000),
            transaction(id = 2, category = salary, amount = 3_000_000)
        )

        useCase(november).test {
            assertEquals(listOf(CategoryExpense(food, 10_000, 1f, 100)), awaitItem())
        }
    }

    @Test
    fun invoke_noExpenses_isEmpty() = runTest {
        val useCase = useCase(transaction(id = 1, category = salary, amount = 3_000_000))

        useCase(november).test {
            assertTrue(awaitItem().isEmpty())
        }
    }

    @Test
    fun invoke_excludesUnknownCategoryFromItemsAndRatio() = runTest {
        val unknown = food.copy(id = 99)
        val useCase = useCase(
            transaction(id = 1, category = food, amount = 10_000),
            transaction(id = 2, category = unknown, amount = 90_000)
        )

        useCase(november).test {
            // 찾지 못한 카테고리는 빠지고, 남은 항목의 비율로 다시 계산한다
            assertEquals(listOf(CategoryExpense(food, 10_000, 1f, 100)), awaitItem())
        }
    }

    // 기간 (#102)

    @Test
    fun invoke_week_includesOnlyMondayToSunday() = runTest {
        // 2026-11-30(월) ~ 12-06(일) 주: 달을 넘는 주도 한 범위로 집계한다
        val useCase = useCase(
            transaction(id = 1, category = food, amount = 1_000, date = LocalDate.of(2026, 11, 29)),
            transaction(id = 2, category = food, amount = 2_000, date = LocalDate.of(2026, 11, 30)),
            transaction(
                id = 3,
                category = transport,
                amount = 3_000,
                date = LocalDate.of(2026, 12, 6)
            ),
            transaction(id = 4, category = food, amount = 4_000, date = LocalDate.of(2026, 12, 7))
        )

        useCase(StatisticsPeriod.Week(LocalDate.of(2026, 11, 30))).test {
            assertEquals(
                listOf(transport to 3_000L, food to 2_000L),
                awaitItem().map { it.category to it.amount }
            )
        }
    }

    @Test
    fun invoke_year_includesWholeYear() = runTest {
        val useCase = useCase(
            transaction(id = 1, category = food, amount = 1_000, date = LocalDate.of(2025, 12, 31)),
            transaction(id = 2, category = food, amount = 2_000, date = LocalDate.of(2026, 1, 1)),
            transaction(id = 3, category = food, amount = 3_000, date = LocalDate.of(2026, 12, 31)),
            transaction(id = 4, category = food, amount = 4_000, date = LocalDate.of(2027, 1, 1))
        )

        useCase(StatisticsPeriod.Year(2026)).test {
            assertEquals(listOf(5_000L), awaitItem().map { it.amount })
        }
    }

    @Test
    fun invoke_custom_includesEndDate() = runTest {
        // 2026-01-01 ~ 03-31: 끝일 하루도 포함하고 다음 날은 뺀다
        val useCase = useCase(
            transaction(id = 1, category = food, amount = 1_000, date = LocalDate.of(2025, 12, 31)),
            transaction(id = 2, category = food, amount = 2_000, date = LocalDate.of(2026, 1, 1)),
            transaction(
                id = 3,
                category = transport,
                amount = 3_000,
                date = LocalDate.of(2026, 3, 31)
            ),
            transaction(id = 4, category = food, amount = 4_000, date = LocalDate.of(2026, 4, 1))
        )

        useCase(StatisticsPeriod.Custom(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31))).test {
            val expenses = awaitItem()
            assertEquals(
                listOf(transport to 3_000L, food to 2_000L),
                expenses.map {
                    it.category to
                        it.amount
                }
            )
            assertEquals(listOf(60, 40), expenses.map { it.percent })
        }
    }

    // 카테고리 저장소에는 food, transport, salary만 있다
    private fun useCase(vararg transactions: Transaction) = GetCategoryExpensesUseCase(
        FakeTransactionRepository(transactions.toList()),
        FakeCategoryRepository(listOf(food, transport, salary))
    )

    private fun transaction(
        id: Long,
        category: Category,
        amount: Long,
        date: LocalDate = LocalDate.of(2026, 11, 9)
    ) = Transaction(
        id = id,
        amount = amount,
        type = category.type,
        categoryId = category.id,
        date = date,
        createdAt = Instant.parse("2026-11-09T03:00:00Z")
    )
}
