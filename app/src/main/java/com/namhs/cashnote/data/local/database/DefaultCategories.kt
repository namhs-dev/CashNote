package com.namhs.cashnote.data.local.database

import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.domain.model.TransactionType

/**
 * DB 최초 생성 시 넣을 기본 카테고리.
 *
 * id를 고정해 두어 어디서든 같은 id로 기본 카테고리를 찾을 수 있게 한다.
 * 이름은 UI 문자열이 아니라 DB 초기 데이터이므로 strings.xml이 아닌 코드에 둔다.
 * 실제 삽입은 RoomDatabase.Callback.onCreate에서 한다.
 *
 * 마지막 값은 정렬 순서(sort_order)다. v5 → v6 migration과 같은 규칙으로 id와 같게 둔다.
 * 순서는 같은 유형 안에서만 비교하므로, 나중에 끼워 넣을 카테고리는 앞뒤 값을 함께 조정한다.
 * (#146: 생활용품(id 11)을 기타 지출 앞에 끼우려고 기타 지출을 8로 옮겼다. 수입과 값이 겹쳐도 상관없다)
 * 목록도 정렬 순서대로 둔다. observeAll(정렬 순서, id 순)과 같은 순서여야 한다.
 *
 * 기본 카테고리는 새 설치에서만 들어간다. 기존 사용자 DB에는 넣지 않는다.
 */
object DefaultCategories {
    val all: List<CategoryEntity> = listOf(
        // 지출
        CategoryEntity(1, "식비", TransactionType.EXPENSE, "food", 0xFFFF8A65, 1),
        CategoryEntity(2, "교통", TransactionType.EXPENSE, "transport", 0xFF4FC3F7, 2),
        CategoryEntity(3, "쇼핑", TransactionType.EXPENSE, "shopping", 0xFFBA68C8, 3),
        CategoryEntity(4, "주거·통신", TransactionType.EXPENSE, "housing", 0xFF7986CB, 4),
        CategoryEntity(5, "의료·건강", TransactionType.EXPENSE, "health", 0xFFE57373, 5),
        CategoryEntity(6, "문화·여가", TransactionType.EXPENSE, "leisure", 0xFFFFD54F, 6),
        CategoryEntity(11, "생활용품", TransactionType.EXPENSE, "household", 0xFFAED581, 7),
        CategoryEntity(7, "기타 지출", TransactionType.EXPENSE, "etc", 0xFF90A4AE, 8),
        // 수입
        CategoryEntity(8, "급여", TransactionType.INCOME, "salary", 0xFF81C784, 8),
        CategoryEntity(9, "용돈", TransactionType.INCOME, "allowance", 0xFF4DB6AC, 9),
        CategoryEntity(10, "기타 수입", TransactionType.INCOME, "etc", 0xFFA1887F, 10)
    )
}
