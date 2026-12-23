package com.namhs.cashnote.presentation.statusnotification

import com.namhs.cashnote.presentation.widget.ExpenseWidgetState

/** 보낸 내용을 기록한다. [dismiss]는 사용자가 알림을 밀어서 지운 것이다 (#261) */
class FakePoster : StatusNotificationPoster {
    val posted = mutableListOf<ExpenseWidgetState>()
    var showing = false
    var failNext = false

    fun dismiss() {
        showing = false
    }

    override fun isShowing(): Boolean = showing

    override fun post(state: ExpenseWidgetState) {
        if (failNext) {
            failNext = false
            throw IllegalStateException("보내기 실패")
        }
        posted += state
        showing = true
    }

    override fun cancel() {
        showing = false
    }
}

/** 부른 메서드 이름을 차례로 기록한다 (#261) */
class FakeDailyScheduler : StatusNotificationDailyScheduler {
    val calls = mutableListOf<String>()

    override fun ensureScheduled() {
        calls += "ensureScheduled"
    }

    override fun schedule() {
        calls += "schedule"
    }

    override fun refreshNow() {
        calls += "refreshNow"
    }

    override fun scheduleNextFromWorker() {
        calls += "scheduleNextFromWorker"
    }

    override fun cancel() {
        calls += "cancel"
    }
}
