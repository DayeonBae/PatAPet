package com.patapet.data

import androidx.annotation.DrawableRes
import com.patapet.R

// 상품 종류 (소모품/가구)
enum class ItemKind { CONSUMABLE, FURNITURE }

// 가구 놓는 장소
enum class Place(val label: String) { ROOM("방"), BATH("욕실"), YARD("마당") }

// 상품 정보
data class ShopItem(
    val id: String,
    val name: String,
    val description: String,
    val price: Int,
    val kind: ItemKind,
    @DrawableRes val icon: Int,
    val place: Place = Place.ROOM
)

// 가구 효과
data class Modifiers(
    var fullnessDecay: Double = 1.0,
    var happinessDecay: Double = 1.0,
    var cleanlinessDecay: Double = 1.0,
    var fatigueGain: Double = 1.0,
    var sleepRecover: Double = 1.0,
    var playBonus: Double = 1.0,
    var bathCleanBonus: Double = 0.0,
    var bathHappyBonus: Double = 0.0,
    var bathFatigueRelief: Double = 0.0,
    var nightLight: Boolean = false
)

// 상점 상품 목록
object ShopCatalog {
    // 소모품
    const val FOOD_BASIC = "food_basic"
    const val FOOD_PREMIUM = "food_premium"
    const val SHAMPOO = "shampoo"
    const val VITAMIN = "vitamin"

    // 방 가구
    const val FURN_CUSHION = "furn_cushion"
    const val FURN_TOYBOX = "furn_toybox"
    const val FURN_FEEDER = "furn_feeder"
    const val FURN_PURIFIER = "furn_purifier"
    const val FURN_PLAYMAT = "furn_playmat"
    const val FURN_PLANT = "furn_plant"
    const val FURN_WINDOW = "furn_window"
    const val FURN_LAMP = "furn_lamp"

    // 욕실 가구
    const val BATH_TUB = "bath_tub"
    const val BATH_DUCK = "bath_duck"
    const val BATH_TOWEL = "bath_towel"

    // 마당 가구
    const val YARD_HOUSE = "yard_house"
    const val YARD_SLIDE = "yard_slide"
    const val YARD_FLOWERS = "yard_flowers"
    const val YARD_LAMP = "yard_lamp"

    val items: List<ShopItem> = listOf(
        ShopItem(FOOD_BASIC, "기본 사료", "포만감 +25", 30, ItemKind.CONSUMABLE, R.drawable.item_food_basic),
        ShopItem(FOOD_PREMIUM, "고급 간식", "포만감 +40, 행복도 +10", 80, ItemKind.CONSUMABLE, R.drawable.item_food_premium),
        ShopItem(SHAMPOO, "향기 샴푸", "목욕할 때 자동 사용. 청결도 100%로, 행복도 +5", 50, ItemKind.CONSUMABLE, R.drawable.item_shampoo),
        ShopItem(VITAMIN, "영양제", "피로도 -30", 60, ItemKind.CONSUMABLE, R.drawable.item_vitamin),

        ShopItem(FURN_WINDOW, "창문", "햇살이 들어와 행복도가 천천히 감소 (-15%)", 200, ItemKind.FURNITURE, R.drawable.img_window),
        ShopItem(FURN_LAMP, "스탠드 램프", "눌러서 불을 끄고 재울 수 있어요. 잠잘 때 피로도 회복 1.5배", 250, ItemKind.FURNITURE, R.drawable.img_lamp_on),
        ShopItem(FURN_CUSHION, "푹신한 쿠션", "잠잘 때 피로도 회복 2배", 300, ItemKind.FURNITURE, R.drawable.furn_cushion),
        ShopItem(FURN_TOYBOX, "장난감 상자", "행복도가 천천히 감소 (-40%)", 250, ItemKind.FURNITURE, R.drawable.furn_toybox),
        ShopItem(FURN_FEEDER, "자동 급식기", "포만감이 천천히 감소 (-40%)", 400, ItemKind.FURNITURE, R.drawable.furn_feeder),
        ShopItem(FURN_PURIFIER, "공기청정기", "청결도가 천천히 감소 (-40%)", 350, ItemKind.FURNITURE, R.drawable.furn_purifier),
        ShopItem(FURN_PLAYMAT, "놀이 매트", "놀아주기 행복도 1.5배", 200, ItemKind.FURNITURE, R.drawable.furn_playmat),
        ShopItem(FURN_PLANT, "화분", "편안한 분위기로 피로도 천천히 증가 (-20%)", 150, ItemKind.FURNITURE, R.drawable.furn_plant),

        ShopItem(BATH_TUB, "욕조", "목욕할 때 청결도 +30 추가", 300, ItemKind.FURNITURE, R.drawable.bath_tub, Place.BATH),
        ShopItem(BATH_DUCK, "러버덕", "목욕할 때 행복도 +10", 120, ItemKind.FURNITURE, R.drawable.bath_duck, Place.BATH),
        ShopItem(BATH_TOWEL, "보송보송 수건", "목욕 후 피로도 -10", 150, ItemKind.FURNITURE, R.drawable.bath_towel, Place.BATH),

        ShopItem(YARD_HOUSE, "펫 하우스", "피로도 천천히 증가 (-15%)", 350, ItemKind.FURNITURE, R.drawable.yard_house, Place.YARD),
        ShopItem(YARD_SLIDE, "미끄럼틀", "마당에서 놀 때 행복도 1.3배", 400, ItemKind.FURNITURE, R.drawable.yard_slide, Place.YARD),
        ShopItem(YARD_FLOWERS, "꽃밭", "행복도 천천히 감소 (-10%)", 200, ItemKind.FURNITURE, R.drawable.yard_flowers, Place.YARD),
        ShopItem(YARD_LAMP, "정원 가로등", "밤에도 마당이 밝아요. 없으면 밤에는 놀이 효과 절반", 180, ItemKind.FURNITURE, R.drawable.yard_lamp, Place.YARD)
    )

    // ID 로 상품 찾기
    fun find(id: String) = items.firstOrNull { it.id == id }

    // 먹이 목록
    val foods get() = items.filter { it.id == FOOD_BASIC || it.id == FOOD_PREMIUM }

    // 배치된 가구 효과 계산
    fun modifiersFor(placed: Set<String>): Modifiers {
        val m = Modifiers()
        if (FURN_CUSHION in placed) m.sleepRecover *= 2.0
        if (FURN_TOYBOX in placed) m.happinessDecay *= 0.6
        if (FURN_FEEDER in placed) m.fullnessDecay *= 0.6
        if (FURN_PURIFIER in placed) m.cleanlinessDecay *= 0.6
        if (FURN_PLAYMAT in placed) m.playBonus *= 1.5
        if (FURN_PLANT in placed) m.fatigueGain *= 0.8
        if (FURN_WINDOW in placed) m.happinessDecay *= 0.85
        if (FURN_LAMP in placed) m.sleepRecover *= 1.5
        if (BATH_TUB in placed) m.bathCleanBonus += 30
        if (BATH_DUCK in placed) m.bathHappyBonus += 10
        if (BATH_TOWEL in placed) m.bathFatigueRelief += 10
        if (YARD_HOUSE in placed) m.fatigueGain *= 0.85
        if (YARD_SLIDE in placed) m.playBonus *= 1.3
        if (YARD_FLOWERS in placed) m.happinessDecay *= 0.9
        if (YARD_LAMP in placed) m.nightLight = true
        return m
    }
}
