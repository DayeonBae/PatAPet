package com.patapet.data

// 키우는 펫의 상태
data class PetState(
    val type: PetType,
    val name: String,
    var stage: Int = 1,
    var growth: Double = 0.0,
    var fullness: Double = GameConfig.INITIAL_STAT,
    var happiness: Double = GameConfig.INITIAL_STAT,
    var cleanliness: Double = GameConfig.INITIAL_STAT,
    var fatigue: Double = GameConfig.INITIAL_FATIGUE,
    var sleeping: Boolean = false,
    val adoptedAt: Long = System.currentTimeMillis(),
    var lastUpdate: Long = System.currentTimeMillis()
) {
    val isAdult get() = stage >= GameConfig.MAX_STAGE

    // 돌봄 점수 (스탯 평균)
    val careScore get() = (fullness + happiness + cleanliness + (100 - fatigue)) / 4.0

    // 스탯을 0~100 으로 맞춤
    fun clampStats() {
        fullness = fullness.coerceIn(0.0, 100.0)
        happiness = happiness.coerceIn(0.0, 100.0)
        cleanliness = cleanliness.coerceIn(0.0, 100.0)
        fatigue = fatigue.coerceIn(0.0, 100.0)
        growth = growth.coerceIn(0.0, 100.0)
    }
}

// 다 키운 펫 기록
data class GraduateRecord(
    val name: String,
    val type: PetType,
    val adoptedAt: Long,
    val graduatedAt: Long
)

// 전체 게임 데이터
data class GameState(
    var gold: Int = GameConfig.START_GOLD,
    var pet: PetState? = null,
    val inventory: MutableMap<String, Int> = mutableMapOf(),
    val ownedFurniture: MutableSet<String> = mutableSetOf(),
    val placedFurniture: MutableSet<String> = mutableSetOf(),
    val collection: MutableSet<String> = mutableSetOf(),
    val graduates: MutableList<GraduateRecord> = mutableListOf(),
    var notificationsEnabled: Boolean = true,
    var adultNoticeShown: Boolean = false,
    var tutorialSeen: Boolean = false,

    val warnedStats: MutableSet<String> = mutableSetOf()
) {
    // 아이템 개수
    fun itemCount(id: String) = inventory[id] ?: 0

    // 아이템 추가
    fun addItem(id: String, n: Int = 1) {
        inventory[id] = itemCount(id) + n
    }

    // 아이템 사용
    fun useItem(id: String): Boolean {
        val c = itemCount(id)
        if (c <= 0) return false
        if (c == 1) inventory.remove(id) else inventory[id] = c - 1
        return true
    }

    // 새 펫 입양
    fun adopt(type: PetType, name: String) {
        val now = System.currentTimeMillis()
        pet = PetState(type = type, name = name, adoptedAt = now, lastUpdate = now)
        collection.add(PetType.collectionKey(type, 1))
        adultNoticeShown = false
        warnedStats.clear()
    }

    // 다 자란 펫 보내고 기록
    fun graduate() {
        val p = pet ?: return
        graduates.add(GraduateRecord(p.name, p.type, p.adoptedAt, System.currentTimeMillis()))
        pet = null
        warnedStats.clear()
    }
}
