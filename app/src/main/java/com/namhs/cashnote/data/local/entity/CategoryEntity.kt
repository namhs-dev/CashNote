package com.namhs.cashnote.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.namhs.cashnote.domain.model.TransactionType

/**
 * 거래 카테고리를 저장하는 Room Entity.
 */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** 카테고리 이름 */
    val name: String,
    /** 이 카테고리를 쓰는 거래 유형(수입/지출) */
    val type: TransactionType,
    /** 아이콘 키. presentation 계층에서 실제 아이콘으로 매핑한다. */
    val icon: String,
    /** 표시 색상. 0xAARRGGBB 형식의 ARGB 값 */
    val color: Long,
    /**
     * 같은 유형(수입/지출) 안의 표시 순서. 작을수록 앞이고, 같으면 id 순이다.
     * v6에서 추가했고, 그 전에 있던 카테고리는 id 값으로 채운다
     */
    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0
)
