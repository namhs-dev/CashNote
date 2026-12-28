package com.namhs.cashnote.presentation.component

import androidx.annotation.DrawableRes
import com.namhs.cashnote.R

/**
 * 카테고리 아이콘 이름(Category.icon에 저장된 값)과 드로어블의 짝. 순서는 아이콘을 늘어놓을 때의 순서다.
 *
 * 이름은 DB와 백업 파일에 저장되므로 바꾸거나 지우지 않는다.
 */
val categoryIcons: Map<String, Int> = linkedMapOf(
    "food" to R.drawable.ic_category_food,
    "cafe" to R.drawable.ic_category_cafe,
    "drink" to R.drawable.ic_category_drink,
    "grocery" to R.drawable.ic_category_grocery,
    "transport" to R.drawable.ic_category_transport,
    "taxi" to R.drawable.ic_category_taxi,
    "car" to R.drawable.ic_category_car,
    "fuel" to R.drawable.ic_category_fuel,
    "shopping" to R.drawable.ic_category_shopping,
    "clothes" to R.drawable.ic_category_clothes,
    "beauty" to R.drawable.ic_category_beauty,
    "household" to R.drawable.ic_category_household,
    "housing" to R.drawable.ic_category_housing,
    "phone" to R.drawable.ic_category_phone,
    "utility" to R.drawable.ic_category_utility,
    "subscription" to R.drawable.ic_category_subscription,
    "health" to R.drawable.ic_category_health,
    "medicine" to R.drawable.ic_category_medicine,
    "fitness" to R.drawable.ic_category_fitness,
    "insurance" to R.drawable.ic_category_insurance,
    "leisure" to R.drawable.ic_category_leisure,
    "travel" to R.drawable.ic_category_travel,
    "game" to R.drawable.ic_category_game,
    "book" to R.drawable.ic_category_book,
    "pet" to R.drawable.ic_category_pet,
    "baby" to R.drawable.ic_category_baby,
    "gift" to R.drawable.ic_category_gift,
    "event" to R.drawable.ic_category_event,
    "salary" to R.drawable.ic_category_salary,
    "allowance" to R.drawable.ic_category_allowance,
    "invest" to R.drawable.ic_category_invest,
    "interest" to R.drawable.ic_category_interest,
    "sidejob" to R.drawable.ic_category_sidejob,
    "refund" to R.drawable.ic_category_refund,
    "card" to R.drawable.ic_category_card,
    "etc" to R.drawable.ic_category_etc
)

/** 아이콘 이름의 드로어블. 모르는 이름이면 기타(···) */
@DrawableRes
fun categoryIconRes(icon: String): Int = categoryIcons[icon] ?: R.drawable.ic_category_etc
