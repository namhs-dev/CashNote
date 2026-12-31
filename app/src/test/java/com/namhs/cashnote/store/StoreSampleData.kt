package com.namhs.cashnote.store

import com.namhs.cashnote.domain.model.BudgetStatus
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.CategoryExpense
import com.namhs.cashnote.domain.model.ExchangeRate
import com.namhs.cashnote.domain.model.ForeignAmount
import com.namhs.cashnote.domain.model.MonthlySummary
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.model.PendingPaymentCard
import com.namhs.cashnote.domain.model.PercentRounding
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.RecurringTransactionWithCategory
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.TransactionWithCategory
import com.namhs.cashnote.presentation.cardpayment.CardPaymentListUiState
import com.namhs.cashnote.presentation.category.CategoryManageUiState
import com.namhs.cashnote.presentation.home.DailyTransactions
import com.namhs.cashnote.presentation.home.HomeUiState
import com.namhs.cashnote.presentation.quickrecord.QuickRecordUiState
import com.namhs.cashnote.presentation.recurring.RecurringListUiState
import com.namhs.cashnote.presentation.statistics.StatisticsUiState
import com.namhs.cashnote.presentation.transaction.TransactionEditUiState
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/**
 * 스토어 스크린샷용 예시 데이터. 2026년 11월 17일(화) 기준이다.
 *
 * 카테고리는 앱을 처음 설치했을 때와 같은 기본 카테고리(DefaultCategories)의 이름·색을 쓴다.
 */
object StoreSampleData {
    private val month = YearMonth.of(2026, 11)

    private val food = expense(1, "식비", "food", 0xFFFF8A65)
    private val transport = expense(2, "교통", "transport", 0xFF4FC3F7)
    private val shopping = expense(3, "쇼핑", "shopping", 0xFFBA68C8)
    private val housing = expense(4, "주거·통신", "housing", 0xFF7986CB)
    private val health = expense(5, "의료·건강", "health", 0xFFE57373)
    private val leisure = expense(6, "문화·여가", "leisure", 0xFFFFD54F)

    // 1.2부터 새 설치 기본 카테고리. 기타 지출 바로 앞에 둔다 (#146)
    private val household = expense(11, "생활용품", "household", 0xFFAED581)
    private val etcExpense = expense(7, "기타 지출", "etc", 0xFF90A4AE)
    private val salary = Category(8, "급여", TransactionType.INCOME, "salary", 0xFF81C784)

    private val expenseCategories =
        listOf(food, transport, shopping, housing, health, leisure, household, etcExpense)

    // 02 내역 입력에서만 쓰는 순서 (#373)
    private val foreignEditCategories =
        listOf(food, housing, health, transport, leisure, household, shopping, etcExpense)

    // 24.99달러 × 1,450.5 = 36,248원 (반올림)
    private val usdRate = ExchangeRate(
        currencyCode = "USD",
        currencyName = "미국 달러",
        unit = 1,
        baseRate = BigDecimal("1450.5"),
        rateDate = LocalDate.of(2026, 11, 17),
        // 한국 시각 낮 12시
        updatedAt = Instant.parse("2026-11-17T03:00:00Z")
    )
    private val bookUsd = ForeignAmount("USD", BigDecimal("24.99"), usdRate.ratePerUnit)

    // 1,200엔 × 9.35(100엔 935원) = 11,220원
    private val ramenJpy = ForeignAmount("JPY", BigDecimal("1200"), BigDecimal("9.35"))

    // 지출 합계는 통계 화면의 카테고리별 합계와 같다
    private const val TOTAL_INCOME = 4_500_000L
    private const val TOTAL_EXPENSE = 1_184_300L

    val home = HomeUiState(
        month = month,
        isLoading = false,
        dailyGroups = listOf(
            // 외화 거래를 맨 위에 둔다. 세 번째 줄부터는 추가(+) 버튼에 가려진다
            day(
                17,
                item(1, 11_220, food, "도쿄 라멘", 17, foreign = ramenJpy),
                item(2, 36_248, shopping, "해외 직구 책", 17, foreign = bookUsd)
            ),
            day(
                16,
                item(3, 9_000, food, "점심 김치찌개", 16),
                item(4, 1_500, transport, "출근 버스", 16)
            ),
            day(
                15,
                item(5, 15_000, leisure, "영화 관람", 15),
                item(6, 5_500, food, "카페", 15, PaymentMethod.CASH)
            ),
            day(10, item(7, TOTAL_INCOME, salary, "11월 급여", 10, PaymentMethod.OTHER))
        ),
        summary = MonthlySummary(income = TOTAL_INCOME, expense = TOTAL_EXPENSE),
        // 79% 사용: 경고(80%) 전 단계
        budget = BudgetStatus(budget = 1_500_000, spent = TOTAL_EXPENSE)
    )

    // 금액이 매번 다른 반복 거래(06의 가스비)가 지난 결제일의 금액 입력을 기다린다 (#187)
    private val pendingPayment = PendingPaymentCard(count = 1, isVisible = true)

    /**
     * 01 내역. 첫인상이라 대기 카드는 "금액 입력이 필요한 결제" 하나만 둔다 (#248).
     * 카드 결제 취소 안내 줄은 오류처럼 보여 넣지 않는다.
     * 대기 카드만큼 목록이 내려와, 17일에 외화 거래를 한 건만 두어 금액이 추가(+) 버튼에 반쯤 가려지지 않게 한다 (#370)
     */
    val homeLight = home.copy(
        dailyGroups = listOf(day(17, item(1, 11_220, food, "도쿄 라멘", 17, foreign = ramenJpy))) +
            home.dailyGroups.drop(1),
        pendingCard = pendingPayment
    )

    /**
     * 05 내역 다크. 스토어 마지막 장. 01과 겹치지 않게 예산 80% 경고(85% 사용)를 보여 준다 (#304).
     * 지출은 통계(03)와 같아야 하므로 예산만 낮춘다.
     * 경고 문구만큼 목록이 내려와 두 줄만 보인다. 그 아래 줄이 반쯤 잘려 보이지 않게 거래를 두 건만 둔다 (#370).
     * "카드 결제 N건 기록 대기" 카드의 수는 07 목록과 같다 (#248)
     */
    val homeDark = home.copy(
        dailyGroups = listOf(
            day(
                17,
                item(2, 36_248, shopping, "해외 직구 책", 17, foreign = bookUsd),
                item(8, 4_800, food, "회사 앞 커피", 17)
            )
        ),
        budget = BudgetStatus(budget = 1_400_000, spent = TOTAL_EXPENSE),
        cardPaymentCard = PendingPaymentCard(count = 3, isVisible = true)
    )

    val foreignEdit = TransactionEditUiState(
        amountInput = "24.99",
        currencyCode = "USD",
        exchangeRates = listOf(usdRate),
        appliedRate = usdRate.ratePerUnit,
        rateDate = usdRate.rateDate,
        rateUpdatedAt = usdRate.updatedAt,
        categories = foreignEditCategories,
        selectedCategoryId = shopping.id,
        date = LocalDate.of(2026, 11, 17),
        memo = "해외 직구 책",
        paymentMethod = PaymentMethod.CARD
    )

    private val statisticsAmounts = listOf(
        food to 412_000L,
        housing to 350_000L,
        shopping to 141_300L,
        transport to 98_000L,
        leisure to 84_000L,
        household to 45_000L,
        health to 32_000L,
        etcExpense to 22_000L
    )

    // 앱과 같은 방식으로 정수 퍼센트를 나눠 범례 합이 100%가 되게 한다 (#174)
    private val statisticsPercents =
        PercentRounding.largestRemainder(statisticsAmounts.map { (_, amount) -> amount })

    val statistics = StatisticsUiState(
        period = StatisticsPeriod.Month(month),
        today = month.atEndOfMonth(),
        isLoading = false,
        expenses = statisticsAmounts.mapIndexed { index, (category, amount) ->
            CategoryExpense(
                category = category,
                amount = amount,
                ratio = amount.toFloat() / TOTAL_EXPENSE,
                percent = statisticsPercents[index]
            )
        }
    )

    val categoryManage = CategoryManageUiState(
        type = TransactionType.EXPENSE,
        categories = expenseCategories
    )

    // 결제일 순서. 실제 서비스 이름은 쓰지 않는다
    val recurringList = RecurringListUiState(
        isLoading = false,
        items = listOf(
            recurring(1, "월세", 500_000, housing, PaymentMethod.BANK_TRANSFER, 5),
            recurring(2, "통신비", 65_000, housing, PaymentMethod.CARD, 15),
            recurring(3, "OTT 구독", 13_500, leisure, PaymentMethod.CARD, 20),
            // 금액이 매번 다르므로 결제일에 알림을 보내고, 금액은 예상 금액이다
            recurring(4, "가스비", 48_000, housing, PaymentMethod.BANK_TRANSFER, 25, varies = true)
        ),
        // 맨 위의 입력 대기 줄. 홈의 "금액 입력이 필요한 결제" 카드와 같은 1건 (#248)
        pendingCount = pendingPayment.count
    )

    // 카드 결제 알림으로 모인 기록 대기 (#130). 먼저 온 순서. 시각은 한국 시각 11월 17일
    val cardPaymentList = CardPaymentListUiState(
        isLoading = false,
        items = listOf(
            pendingCard(
                1,
                CardCompany.SAMSUNG,
                12_000,
                "2026-11-17T03:34:00Z",
                CardNotificationSource.KAKAO_TALK
            ),
            pendingCard(
                2,
                CardCompany.HYUNDAI,
                45_000,
                "2026-11-17T06:12:00Z",
                CardNotificationSource.CARD_APP
            ),
            pendingCard(
                3,
                CardCompany.SHINHAN,
                8_500,
                "2026-11-17T10:48:00Z",
                CardNotificationSource.SMS
            )
        )
    )

    // 빠른 기록 방법 (#248). 위젯·타일을 바로 추가할 수 있는 기기
    val quickRecord = QuickRecordUiState(isWidgetPinSupported = true, isTileRequestSupported = true)

    private fun pendingCard(
        id: Long,
        company: CardCompany,
        amount: Long,
        postedAt: String,
        source: CardNotificationSource
    ) = PendingCardPayment(id, company, amount, Instant.parse(postedAt), source)

    private fun recurring(
        id: Long,
        name: String,
        amount: Long,
        category: Category,
        paymentMethod: PaymentMethod,
        dayOfMonth: Int,
        varies: Boolean = false
    ) = RecurringTransactionWithCategory(
        recurring = RecurringTransaction(
            id = id,
            name = name,
            amount = amount,
            type = category.type,
            categoryId = category.id,
            paymentMethod = paymentMethod,
            dayOfMonth = dayOfMonth,
            startDate = month.atDay(1),
            amountVaries = varies
        ),
        category = category
    )

    private fun expense(id: Long, name: String, icon: String, color: Long) =
        Category(id, name, TransactionType.EXPENSE, icon, color)

    private fun day(dayOfMonth: Int, vararg items: TransactionWithCategory) =
        DailyTransactions(month.atDay(dayOfMonth), items.toList())

    private fun item(
        id: Long,
        amount: Long,
        category: Category,
        memo: String,
        dayOfMonth: Int,
        paymentMethod: PaymentMethod = PaymentMethod.CARD,
        foreign: ForeignAmount? = null
    ) = TransactionWithCategory(
        transaction = Transaction(
            id = id,
            amount = amount,
            type = category.type,
            categoryId = category.id,
            memo = memo,
            date = month.atDay(dayOfMonth),
            createdAt = Instant.EPOCH,
            foreign = foreign,
            paymentMethod = paymentMethod
        ),
        category = category
    )
}
