package com.namhs.cashnote.data.local.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.namhs.cashnote.data.repository.mapper.toDomain
import com.namhs.cashnote.data.repository.mapper.toEntity
import com.namhs.cashnote.domain.model.ForeignAmount
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 버전별 schemas JSON을 기준으로 migration을 검증한다.
 * 기존 데이터가 남는지와 새 스키마가 Room이 기대하는 모양과 같은지를 확인한다.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        CashNoteDatabase::class.java
    )

    @Test
    fun migrate1To2_keepsTransactionsAndAddsBudgets() {
        // v1: 카테고리 1개와 그 카테고리를 쓰는 거래 1건
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color) " +
                    "VALUES (1, '식비', 'EXPENSE', 'food', 4293227379)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at) " +
                    "VALUES (1, 12500, 'EXPENSE', 1, '점심', 20401, 1762657200000)"
            )
        }

        // v2로 올리면서 스키마가 2.json과 같은지 검증한다
        helper.runMigrationsAndValidate(TEST_DB, 2, true).use { db ->
            db.query("SELECT amount, memo FROM transactions WHERE id = 1").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(12_500L, cursor.getLong(0))
                assertEquals("점심", cursor.getString(1))
            }
            db.query("SELECT COUNT(*) FROM budgets").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate2To3_keepsBudgetsAndAddsExchangeRates() {
        // v2: 예산 1건 (2026-11 → epoch month 2026 × 12 + 11 − 1 = 24322)
        helper.createDatabase(TEST_DB, 2).use { db ->
            db.execSQL("INSERT INTO budgets (start_month, amount) VALUES (24322, 500000)")
        }

        // v3로 올리면서 스키마가 3.json과 같은지 검증한다
        helper.runMigrationsAndValidate(TEST_DB, 3, true).use { db ->
            db.query("SELECT amount FROM budgets WHERE start_month = 24322").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(500_000L, cursor.getLong(0))
            }
            db.query("SELECT COUNT(*) FROM exchange_rates").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate3To4_keepsTransactionsAsKrwAndAddsForeignColumns() {
        // v3: 카테고리 1개와 원화 거래 1건
        helper.createDatabase(TEST_DB, 3).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color) " +
                    "VALUES (1, '식비', 'EXPENSE', 'food', 4293227379)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at) " +
                    "VALUES (1, 12500, 'EXPENSE', 1, '점심', 20401, 1762657200000)"
            )
        }

        // v4로 올리면서 스키마가 4.json과 같은지 검증한다. 기존 거래의 외화 컬럼은 null이어야 한다
        helper.runMigrationsAndValidate(TEST_DB, 4, true).use { db ->
            db.query(
                "SELECT amount, currency_code, foreign_amount, applied_rate " +
                    "FROM transactions WHERE id = 1"
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(12_500L, cursor.getLong(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
                assertTrue(cursor.isNull(3))
            }
        }
    }

    @Test
    fun migrate4To5_fillsExistingTransactionsAsOther() {
        // v4: 원화 거래 1건과 외화 거래 1건
        helper.createDatabase(TEST_DB, 4).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color) " +
                    "VALUES (1, '식비', 'EXPENSE', 'food', 4293227379)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at) " +
                    "VALUES (1, 12500, 'EXPENSE', 1, '점심', 20401, 1762657200000)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at, " +
                    "currency_code, foreign_amount, applied_rate) " +
                    "VALUES (2, 18131, 'EXPENSE', 1, '커피', 20401, 1762657200000, " +
                    "'USD', '12.50', '1450.5')"
            )
        }

        // v5로 올리면서 스키마가 5.json과 같은지 검증한다. 결제수단을 모르는 기존 거래는 OTHER다
        helper.runMigrationsAndValidate(TEST_DB, 5, true).use { db ->
            db.query("SELECT id, payment_method, currency_code FROM transactions ORDER BY id")
                .use { cursor ->
                    assertEquals(2, cursor.count)
                    cursor.moveToFirst()
                    assertEquals("OTHER", cursor.getString(1))
                    assertTrue(cursor.isNull(2))
                    cursor.moveToNext()
                    assertEquals("OTHER", cursor.getString(1))
                    // 외화 컬럼은 그대로 남는다
                    assertEquals("USD", cursor.getString(2))
                }
        }
    }

    @Test
    fun migrate5To6_keepsDataAndOrdersById() {
        // v5: 기본 카테고리(식비·기타 지출·급여), 사용자가 만든 지출 카테고리(id 11), 그 카테고리를 쓰는 거래
        helper.createDatabase(TEST_DB, 5).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color) VALUES " +
                    "(1, '식비', 'EXPENSE', 'food', 4294937189), " +
                    "(7, '기타 지출', 'EXPENSE', 'etc', 4287669422), " +
                    "(8, '급여', 'INCOME', 'salary', 4286695300), " +
                    "(11, '여행', 'EXPENSE', 'etc', 4283417591)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at, payment_method) " +
                    "VALUES (1, 32000, 'EXPENSE', 11, '숙소', 20401, 1762657200000, 'CARD')"
            )
        }

        // v6으로 올리면서 스키마가 6.json과 같은지 검증한다. 기존 카테고리의 순서는 id 그대로다
        helper.runMigrationsAndValidate(TEST_DB, 6, true).use { db ->
            db.query(
                "SELECT amount, category_id, memo, payment_method FROM transactions WHERE id = 1"
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(32_000L, cursor.getLong(0))
                assertEquals(11L, cursor.getLong(1))
                assertEquals("숙소", cursor.getString(2))
                assertEquals("CARD", cursor.getString(3))
            }
            db.query("SELECT COUNT(*) FROM categories WHERE sort_order != id").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
            db.query(
                "SELECT id FROM categories WHERE type = 'EXPENSE' ORDER BY sort_order, id"
            ).use { cursor ->
                val ids = mutableListOf<Long>()
                while (cursor.moveToNext()) ids += cursor.getLong(0)
                assertEquals(listOf(1L, 7L, 11L), ids)
            }
            db.query("SELECT COUNT(*) FROM categories").use { cursor ->
                cursor.moveToFirst()
                assertEquals(4, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate6To7_keepsDataAndAddsRecurring() {
        // v6: 정렬 순서를 바꾼 카테고리와 그 카테고리를 쓰는 거래
        helper.createDatabase(TEST_DB, 6).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color, sort_order) VALUES " +
                    "(1, '식비', 'EXPENSE', 'food', 4294937189, 2), " +
                    "(11, '생활용품', 'EXPENSE', 'household', 4289614209, 1)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at, payment_method) " +
                    "VALUES (1, 8900, 'EXPENSE', 11, '세제', 20433, 1762657200000, 'CARD')"
            )
        }

        // v7로 올리면서 스키마가 7.json과 같은지 검증한다. 기존 데이터는 그대로, 반복 거래는 비어 있다
        helper.runMigrationsAndValidate(TEST_DB, 7, true).use { db ->
            db.query(
                "SELECT amount, category_id, memo, payment_method FROM transactions WHERE id = 1"
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(8_900L, cursor.getLong(0))
                assertEquals(11L, cursor.getLong(1))
                assertEquals("세제", cursor.getString(2))
                assertEquals("CARD", cursor.getString(3))
            }
            db.query("SELECT id FROM categories ORDER BY sort_order, id").use { cursor ->
                val ids = mutableListOf<Long>()
                while (cursor.moveToNext()) ids += cursor.getLong(0)
                assertEquals(listOf(11L, 1L), ids)
            }
            db.query("SELECT COUNT(*) FROM recurring_transactions").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate7To8_keepsRecurringAsFixed() {
        // v7: 카테고리, 11월 25일까지 기록한 반복 거래
        helper.createDatabase(TEST_DB, 7).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color, sort_order) " +
                    "VALUES (4, '주거·통신', 'EXPENSE', 'home', 4288116173, 4)"
            )
            db.execSQL(
                "INSERT INTO recurring_transactions (id, name, amount, type, category_id, " +
                    "payment_method, day_of_month, start_date, enabled, last_recorded_date) " +
                    "VALUES (3, '통신비', 55000, 'EXPENSE', 4, 'BANK_TRANSFER', 25, 20362, 1, 20417)"
            )
        }

        // v8로 올리면서 스키마가 8.json과 같은지 검증한다. 기존 반복 거래는 금액 고정이 된다
        helper.runMigrationsAndValidate(TEST_DB, 8, true).use { db ->
            db.query(
                "SELECT name, amount, day_of_month, enabled, last_recorded_date, amount_varies " +
                    "FROM recurring_transactions WHERE id = 3"
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("통신비", cursor.getString(0))
                assertEquals(55_000L, cursor.getLong(1))
                assertEquals(25, cursor.getInt(2))
                assertEquals(1, cursor.getInt(3))
                assertEquals(20417L, cursor.getLong(4))
                assertEquals(0, cursor.getInt(5))
            }
        }
    }

    @Test
    fun migrate8To9_keepsDataAndAddsEmptyPending() {
        // v8: 카테고리, 11월 20일까지 처리한 금액 변동 반복 거래, 그 반복 거래로 직접 기록한 거래
        helper.createDatabase(TEST_DB, 8).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color, sort_order) " +
                    "VALUES (4, '주거·통신', 'EXPENSE', 'home', 4288116173, 4)"
            )
            db.execSQL(
                "INSERT INTO recurring_transactions (id, name, amount, type, category_id, " +
                    "payment_method, day_of_month, start_date, enabled, last_recorded_date, " +
                    "amount_varies) " +
                    "VALUES (5, '가스비', 40000, 'EXPENSE', 4, 'CARD', 20, 20362, 1, 20412, 1)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at, payment_method) " +
                    "VALUES (1, 43210, 'EXPENSE', 4, '가스비', 20412, 1762657200000, 'CARD')"
            )
        }

        // v9로 올리면서 스키마가 9.json과 같은지 검증한다.
        // 기존 데이터는 그대로이고, 이미 지나간 결제를 소급해 대기로 만들지 않으므로 대기는 비어 있다
        helper.runMigrationsAndValidate(TEST_DB, 9, true).use { db ->
            db.query(
                "SELECT name, last_recorded_date, amount_varies FROM recurring_transactions " +
                    "WHERE id = 5"
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("가스비", cursor.getString(0))
                assertEquals(20412L, cursor.getLong(1))
                assertEquals(1, cursor.getInt(2))
            }
            db.query("SELECT amount, memo FROM transactions WHERE id = 1").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(43_210L, cursor.getLong(0))
                assertEquals("가스비", cursor.getString(1))
            }
            db.query("SELECT COUNT(*) FROM recurring_pending_payments").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate9To10_keepsDataAndAddsEmptyCardTables() {
        // v9: 카테고리와 거래 하나
        helper.createDatabase(TEST_DB, 9).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color, sort_order) " +
                    "VALUES (1, '식비', 'EXPENSE', 'food', 4293227379, 1)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at, payment_method) " +
                    "VALUES (1, 12000, 'EXPENSE', 1, '점심', 20437, 1765769640000, 'CARD')"
            )
        }

        // v10으로 올리면서 스키마가 10.json과 같은지 검증한다.
        // 기존 데이터는 그대로이고, 카드 결제 알림 테이블은 비어 있다(지난 알림을 소급해 읽지 않는다)
        helper.runMigrationsAndValidate(TEST_DB, 10, true).use { db ->
            db.query("SELECT amount, memo, payment_method FROM transactions WHERE id = 1")
                .use { cursor ->
                    assertEquals(1, cursor.count)
                    cursor.moveToFirst()
                    assertEquals(12_000L, cursor.getLong(0))
                    assertEquals("점심", cursor.getString(1))
                    assertEquals("CARD", cursor.getString(2))
                }
            db.query("SELECT COUNT(*) FROM card_payment_pending").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM card_cancel_notices").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate10To11_keepsTransactionsAndAddsEmptyInstallments() {
        // v10: 원화 거래와 외화 거래. transactions를 새로 만들어 옮기므로 모든 칸이 그대로인지 본다
        helper.createDatabase(TEST_DB, 10).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color, sort_order) " +
                    "VALUES (1, '식비', 'EXPENSE', 'food', 4293227379, 1)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at, payment_method) " +
                    "VALUES (3, 12000, 'EXPENSE', 1, '점심', 20437, 1765769640000, 'CASH')"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at, currency_code, " +
                    "foreign_amount, applied_rate, payment_method) " +
                    "VALUES (7, 18131, 'EXPENSE', 1, '커피', 20438, 1765856040000, 'USD', " +
                    "'12.50', '1450.5', 'CARD')"
            )
        }

        helper.runMigrationsAndValidate(TEST_DB, 11, true).use { db ->
            db.query(
                "SELECT id, amount, type, category_id, memo, date, created_at, currency_code, " +
                    "foreign_amount, applied_rate, payment_method, installment_id, " +
                    "installment_round FROM transactions ORDER BY id"
            ).use { cursor ->
                val rows = buildList {
                    while (cursor.moveToNext()) {
                        add((0 until cursor.columnCount).map { cursor.getString(it) })
                    }
                }
                assertEquals(
                    listOf(
                        listOf("3", "12000", "EXPENSE", "1", "점심", "20437", "1765769640000") +
                            listOf(null, null, null, "CASH", null, null),
                        listOf("7", "18131", "EXPENSE", "1", "커피", "20438", "1765856040000") +
                            listOf("USD", "12.50", "1450.5", "CARD", null, null)
                    ),
                    rows
                )
            }
            db.query("SELECT COUNT(*) FROM installments").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate1ToLatest_allMigrationsInOrder() {
        // v1(첫 출시 스키마)에서 최신 버전까지 한 번에 올리는 실제 업데이트 경로
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color) " +
                    "VALUES (1, '식비', 'EXPENSE', 'food', 4293227379)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at) " +
                    "VALUES (1, 12500, 'EXPENSE', 1, '점심', 20401, 1762657200000)"
            )
        }

        helper.runMigrationsAndValidate(TEST_DB, LATEST_VERSION, true).use { db ->
            db.query(
                "SELECT amount, currency_code, payment_method FROM transactions WHERE id = 1"
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(12_500L, cursor.getLong(0))
                assertTrue(cursor.isNull(1))
                assertEquals("OTHER", cursor.getString(2))
            }
            db.query("SELECT sort_order FROM categories WHERE id = 1").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM budgets").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM exchange_rates").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM recurring_pending_payments").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migratedDatabase_opensWithRoomAndDaos() = runBlocking {
        // 스키마 검증만으로는 TypeConverter·Entity 매핑까지 확인되지 않으므로 실제 DB 클래스로 열어 본다
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                "INSERT INTO categories (id, name, type, icon, color) " +
                    "VALUES (1, '식비', 'EXPENSE', 'food', 4293227379)"
            )
            db.execSQL(
                "INSERT INTO transactions " +
                    "(id, amount, type, category_id, memo, date, created_at) " +
                    "VALUES (1, 12500, 'EXPENSE', 1, '점심', 20401, 1762657200000)"
            )
        }
        helper.runMigrationsAndValidate(TEST_DB, LATEST_VERSION, true).close()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.databaseBuilder(context, CashNoteDatabase::class.java, TEST_DB).build()
        try {
            val dao = database.transactionDao()

            // v1에서 넘어온 거래는 결제수단을 모르는 원화 거래로 읽힌다
            val migrated = dao.getById(1)?.toDomain()
            assertEquals(12_500L, migrated?.amount)
            assertEquals(LocalDate.ofEpochDay(20401), migrated?.date)
            assertNull(migrated?.foreign)
            assertEquals(PaymentMethod.OTHER, migrated?.paymentMethod)

            // 마이그레이션된 DB에 카드로 낸 외화 거래를 저장하고 그대로 읽힌다
            val usd = ForeignAmount("USD", BigDecimal("12.50"), BigDecimal("1450.5"))
            val id = dao.insert(
                migrated!!.copy(
                    id = 0,
                    amount = usd.toKrw(),
                    foreign = usd,
                    paymentMethod = PaymentMethod.CARD
                ).toEntity()
            )
            val saved = dao.getById(id)?.toDomain()
            assertEquals(usd, saved?.foreign)
            assertEquals(PaymentMethod.CARD, saved?.paymentMethod)

            // v1에서 넘어온 카테고리도 정렬 순서가 채워져 목록에 그대로 나온다
            val expense = database.categoryDao().observeByType(TransactionType.EXPENSE).first()
            assertEquals(listOf(1L), expense.map { it.id })
            assertEquals(1, expense.single().sortOrder)
        } finally {
            database.close()
        }
    }

    private companion object {
        const val TEST_DB = "migration-test"

        /** CashNoteDatabase의 version. 올리면 같이 올린다 */
        const val LATEST_VERSION = 11
    }
}
