package com.namhs.cashnote.presentation.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.namhs.cashnote.R

/** 카테고리로 고를 수 있는 아이콘 하나. [nameRes]는 스크린리더가 읽는 이름이다 */
data class CategoryIconSpec(@DrawableRes val drawableRes: Int, @StringRes val nameRes: Int)

/**
 * 카테고리 아이콘 이름(Category.icon에 저장된 값)과 드로어블·표시 이름의 짝. 순서는 아이콘을 늘어놓을 때의 순서다.
 *
 * 저장된 값은 DB와 백업 파일에 들어가므로 바꾸거나 지우지 않는다.
 */
val categoryIcons: Map<String, CategoryIconSpec> = linkedMapOf(
    "food" to CategoryIconSpec(R.drawable.ic_category_food, R.string.category_icon_food),
    "cafe" to CategoryIconSpec(R.drawable.ic_category_cafe, R.string.category_icon_cafe),
    "drink" to CategoryIconSpec(R.drawable.ic_category_drink, R.string.category_icon_drink),
    "grocery" to CategoryIconSpec(R.drawable.ic_category_grocery, R.string.category_icon_grocery),
    "transport" to CategoryIconSpec(
        R.drawable.ic_category_transport,
        R.string.category_icon_transport
    ),
    "taxi" to CategoryIconSpec(R.drawable.ic_category_taxi, R.string.category_icon_taxi),
    "car" to CategoryIconSpec(R.drawable.ic_category_car, R.string.category_icon_car),
    "fuel" to CategoryIconSpec(R.drawable.ic_category_fuel, R.string.category_icon_fuel),
    "shopping" to CategoryIconSpec(
        R.drawable.ic_category_shopping,
        R.string.category_icon_shopping
    ),
    "clothes" to CategoryIconSpec(R.drawable.ic_category_clothes, R.string.category_icon_clothes),
    "beauty" to CategoryIconSpec(R.drawable.ic_category_beauty, R.string.category_icon_beauty),
    "household" to CategoryIconSpec(
        R.drawable.ic_category_household,
        R.string.category_icon_household
    ),
    "housing" to CategoryIconSpec(R.drawable.ic_category_housing, R.string.category_icon_housing),
    "phone" to CategoryIconSpec(R.drawable.ic_category_phone, R.string.category_icon_phone),
    "utility" to CategoryIconSpec(R.drawable.ic_category_utility, R.string.category_icon_utility),
    "subscription" to CategoryIconSpec(
        R.drawable.ic_category_subscription,
        R.string.category_icon_subscription
    ),
    "health" to CategoryIconSpec(R.drawable.ic_category_health, R.string.category_icon_health),
    "medicine" to CategoryIconSpec(
        R.drawable.ic_category_medicine,
        R.string.category_icon_medicine
    ),
    "fitness" to CategoryIconSpec(R.drawable.ic_category_fitness, R.string.category_icon_fitness),
    "insurance" to CategoryIconSpec(
        R.drawable.ic_category_insurance,
        R.string.category_icon_insurance
    ),
    "leisure" to CategoryIconSpec(R.drawable.ic_category_leisure, R.string.category_icon_leisure),
    "travel" to CategoryIconSpec(R.drawable.ic_category_travel, R.string.category_icon_travel),
    "game" to CategoryIconSpec(R.drawable.ic_category_game, R.string.category_icon_game),
    "book" to CategoryIconSpec(R.drawable.ic_category_book, R.string.category_icon_book),
    "pet" to CategoryIconSpec(R.drawable.ic_category_pet, R.string.category_icon_pet),
    "baby" to CategoryIconSpec(R.drawable.ic_category_baby, R.string.category_icon_baby),
    "gift" to CategoryIconSpec(R.drawable.ic_category_gift, R.string.category_icon_gift),
    "event" to CategoryIconSpec(R.drawable.ic_category_event, R.string.category_icon_event),
    "salary" to CategoryIconSpec(R.drawable.ic_category_salary, R.string.category_icon_salary),
    "allowance" to CategoryIconSpec(
        R.drawable.ic_category_allowance,
        R.string.category_icon_allowance
    ),
    "invest" to CategoryIconSpec(R.drawable.ic_category_invest, R.string.category_icon_invest),
    "interest" to CategoryIconSpec(
        R.drawable.ic_category_interest,
        R.string.category_icon_interest
    ),
    "sidejob" to CategoryIconSpec(R.drawable.ic_category_sidejob, R.string.category_icon_sidejob),
    "refund" to CategoryIconSpec(R.drawable.ic_category_refund, R.string.category_icon_refund),
    "card" to CategoryIconSpec(R.drawable.ic_category_card, R.string.category_icon_card),
    "etc" to CategoryIconSpec(R.drawable.ic_category_etc, R.string.category_icon_etc)
)

/** 아이콘 이름의 드로어블. 모르는 이름이면 기타(···) */
@DrawableRes
fun categoryIconRes(icon: String): Int =
    categoryIcons[icon]?.drawableRes ?: R.drawable.ic_category_etc
