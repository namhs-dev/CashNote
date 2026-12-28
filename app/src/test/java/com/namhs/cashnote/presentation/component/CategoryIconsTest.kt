package com.namhs.cashnote.presentation.component

import com.namhs.cashnote.R
import com.namhs.cashnote.data.local.database.DefaultCategories
import com.namhs.cashnote.presentation.category.CategoryManageViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryIconsTest {
    @Test
    fun icons_are36WithDistinctDrawablesAndNames() {
        assertEquals(36, categoryIcons.size)
        assertEquals(36, categoryIcons.values.map { it.drawableRes }.toSet().size)
        // 스크린리더가 같은 이름을 두 번 읽으면 구분할 수 없다
        assertEquals(36, categoryIcons.values.map { it.nameRes }.toSet().size)
    }

    @Test
    fun defaultCategoryIcons_areKnown() {
        // 모르는 이름은 조용히 기타(···)로 보이므로 오타를 여기서 잡는다
        DefaultCategories.all.forEach { category ->
            assertTrue("${category.name}: ${category.icon}", category.icon in categoryIcons)
        }
        assertTrue(CategoryManageViewModel.ICON_DEFAULT in categoryIcons)
    }

    @Test
    fun knownIcon_returnsItsDrawable() {
        assertEquals(R.drawable.ic_category_food, categoryIconRes("food"))
    }

    @Test
    fun unknownIcon_fallsBackToEtc() {
        assertEquals(R.drawable.ic_category_etc, categoryIconRes("unknown"))
        assertEquals(R.drawable.ic_category_etc, categoryIconRes(""))
    }
}
