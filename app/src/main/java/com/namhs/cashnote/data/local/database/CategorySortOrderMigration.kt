package com.namhs.cashnote.data.local.database

import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * v5 → v6 자동 migration 뒤에 기존 카테고리의 정렬 순서를 채운다 (#147).
 *
 * 컬럼 추가는 Room이 스키마로 만들고(기본값 0), 여기서는 지금까지 보이던 순서(id)를
 * 그대로 sort_order에 넣는다. 같은 업그레이드 트랜잭션 안에서 실행된다.
 * Room이 생성한 migration은 SQLiteConnection 버전을 부르므로 이쪽을 재정의한다.
 */
class CategorySortOrderMigration : AutoMigrationSpec {
    override fun onPostMigrate(connection: SQLiteConnection) {
        connection.execSQL("UPDATE categories SET sort_order = id")
    }
}
