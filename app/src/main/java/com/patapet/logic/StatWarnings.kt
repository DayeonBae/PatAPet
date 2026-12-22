package com.patapet.logic

import com.patapet.data.GameConfig
import com.patapet.data.PetState

// 스탯 경고 판단
object StatWarnings {
    data class Warning(val key: String, val title: String, val message: String)

    // 지금 경고할 스탯 목록
    fun current(pet: PetState): List<Warning> {
        val list = mutableListOf<Warning>()
        if (pet.fullness < GameConfig.WARN_LOW)
            list += Warning("fullness", "배고파요!", "${pet.name}이(가) 배고파해요. 먹이를 주세요.")
        if (pet.happiness < GameConfig.WARN_LOW)
            list += Warning("happiness", "심심해요…", "${pet.name}이(가) 심심해해요. 놀아주세요.")
        if (pet.cleanliness < GameConfig.WARN_LOW)
            list += Warning("cleanliness", "꼬질꼬질해요", "${pet.name}을(를) 목욕시켜 주세요.")
        if (pet.fatigue > GameConfig.WARN_FATIGUE_HIGH && !pet.sleeping)
            list += Warning("fatigue", "졸려요…", "${pet.name}이(가) 피곤해해요. 펫을 길게 누르거나 램프를 눌러 재워주세요.")
        return list
    }

    // 회복된 스탯 (다시 경고 가능)
    fun recovered(pet: PetState): Set<String> {
        val m = GameConfig.WARN_RESET_MARGIN
        val set = mutableSetOf<String>()
        if (pet.fullness >= GameConfig.WARN_LOW + m) set += "fullness"
        if (pet.happiness >= GameConfig.WARN_LOW + m) set += "happiness"
        if (pet.cleanliness >= GameConfig.WARN_LOW + m) set += "cleanliness"
        if (pet.fatigue <= GameConfig.WARN_FATIGUE_HIGH - m || pet.sleeping) set += "fatigue"
        return set
    }
}
