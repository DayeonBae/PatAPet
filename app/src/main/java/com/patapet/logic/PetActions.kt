package com.patapet.logic

import com.patapet.data.GameConfig
import com.patapet.data.GameState
import com.patapet.data.ShopCatalog

// 펫과의 상호작용
object PetActions {
    data class Result(val success: Boolean, val message: String)

    const val SLEEPING_MSG = "쿨쿨 자고 있어요. 펫을 길게 누르면 깨울 수 있어요."

    // 먹이주기
    fun feed(state: GameState, foodId: String): Result {
        val pet = state.pet ?: return Result(false, "펫이 없어요")
        if (pet.sleeping) return Result(false, SLEEPING_MSG)
        if (pet.fullness >= 100.0) return Result(false, "배불러요! 나중에 줄래?")
        if (!state.useItem(foodId)) return Result(false, "먹이가 없어요. 상점에서 사 올까요?")
        when (foodId) {
            ShopCatalog.FOOD_BASIC -> pet.fullness += 25
            ShopCatalog.FOOD_PREMIUM -> { pet.fullness += 40; pet.happiness += 10 }
        }
        pet.clampStats()
        return Result(true, "냠냠! 맛있어요")
    }

    // 놀아주기 (밤엔 가로등 없으면 효과 절반)
    fun play(state: GameState, isDay: Boolean = true): Result {
        val pet = state.pet ?: return Result(false, "펫이 없어요")
        if (pet.sleeping) return Result(false, SLEEPING_MSG)
        if (pet.fatigue >= GameConfig.PLAY_MAX_FATIGUE) return Result(false, "너무 피곤해요… 좀 쉬고 싶어요")
        if (pet.fullness < 10) return Result(false, "배고파서 놀 힘이 없어요")
        val mods = ShopCatalog.modifiersFor(state.placedFurniture)
        val dark = !isDay && !mods.nightLight
        val nightFactor = if (dark) 0.5 else 1.0
        pet.happiness += 15 * mods.playBonus * nightFactor
        pet.fatigue += 12
        pet.fullness -= 5
        pet.cleanliness -= 8
        pet.clampStats()
        return if (dark) Result(true, "깜깜해서 공이 잘 안 보여요… (효과 절반)")
        else Result(true, "신난다! 또 놀아줘!")
    }

    // 목욕하기
    fun bath(state: GameState): Result {
        val pet = state.pet ?: return Result(false, "펫이 없어요")
        if (pet.sleeping) return Result(false, SLEEPING_MSG)
        if (pet.cleanliness >= 100.0) return Result(false, "이미 깨끗해요!")
        if (state.gold < GameConfig.BATH_COST) return Result(false, "목욕비(${GameConfig.BATH_COST}G)가 부족해요")
        state.gold -= GameConfig.BATH_COST
        val mods = ShopCatalog.modifiersFor(state.placedFurniture)
        pet.happiness += mods.bathHappyBonus
        pet.fatigue -= mods.bathFatigueRelief
        return if (state.useItem(ShopCatalog.SHAMPOO)) {
            pet.cleanliness = 100.0
            pet.happiness += 5
            pet.clampStats()
            Result(true, "향기 샴푸로 반짝반짝! (-${GameConfig.BATH_COST}G)")
        } else {
            pet.cleanliness += 40 + mods.bathCleanBonus
            pet.clampStats()
            Result(true, "뽀득뽀득 깨끗해졌어요 (-${GameConfig.BATH_COST}G)")
        }
    }

    // 영양제
    fun useVitamin(state: GameState): Result {
        val pet = state.pet ?: return Result(false, "펫이 없어요")
        if (!state.useItem(ShopCatalog.VITAMIN)) return Result(false, "영양제가 없어요")
        pet.fatigue -= 30
        pet.clampStats()
        return Result(true, "기운이 나요!")
    }

    // 쓰다듬기
    fun pat(state: GameState): Result {
        val pet = state.pet ?: return Result(false, "")
        if (pet.sleeping) return Result(false, "(새근새근…)")
        pet.happiness += 3
        pet.clampStats()
        return Result(true, listOf("헤헤 좋아요♥", "더 쓰다듬어줘!", "기분 좋아~", "♥♥♥").random())
    }

    // 재우기/깨우기
    fun toggleSleep(state: GameState): Result {
        val pet = state.pet ?: return Result(false, "")
        return if (pet.sleeping) {
            pet.sleeping = false
            Result(true, "잘 잤다!")
        } else {
            if (pet.fatigue < GameConfig.SLEEP_MIN_FATIGUE) return Result(false, "아직 졸리지 않아요!")
            pet.sleeping = true
            Result(true, "잘 자~ Zzz")
        }
    }
}
