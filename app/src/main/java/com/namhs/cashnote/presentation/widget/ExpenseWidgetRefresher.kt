package com.namhs.cashnote.presentation.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate

/** 홈 화면의 위젯을 다시 그린다. 테스트에서 바꿔 끼우려고 나눈다 */
interface ExpenseWidgetUpdater {
    /** 홈 화면에 이 위젯이 하나라도 있는지 */
    suspend fun hasWidgets(): Boolean

    suspend fun updateAll()
}

class GlanceExpenseWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context
) : ExpenseWidgetUpdater {
    override suspend fun hasWidgets(): Boolean =
        GlanceAppWidgetManager(context).getGlanceIds(ExpenseWidget::class.java).isNotEmpty()

    override suspend fun updateAll() = ExpenseWidget().updateAll(context)
}

/**
 * 앱 데이터가 바뀌면 위젯을 다시 그린다 (#113). 앱 프로세스가 사는 동안 Application에서 돌린다.
 *
 * 거래 저장·삭제, 반복 거래 기록, 백업 복원, 예산 변경, 앱 잠금 켜기·끄기, 달 바뀜이
 * 모두 [ExpenseWidgetStateSource] 한 곳에서 잡힌다. 위젯이 없으면 다시 그리지 않는다
 */
class ExpenseWidgetRefresher @Inject constructor(
    private val stateSource: ExpenseWidgetStateSource,
    private val updater: ExpenseWidgetUpdater
) {
    suspend fun run() {
        stateSource.observe()
            // 읽기에 실패하면 위젯은 마지막 값을 둔다. 앱이 죽지 않게 여기서 멈춘다
            .catch { }
            // 다시 그리는 동안 여러 번 바뀌면 마지막 값으로 한 번만 그린다
            .conflate()
            .collect { refresh() }
    }

    private suspend fun refresh() {
        try {
            if (updater.hasWidgets()) updater.updateAll()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 이번에 못 그려도 다음 변경 때 다시 그린다
        }
    }
}
