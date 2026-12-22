package com.patapet.logic

import com.patapet.data.GameConfig
import com.patapet.data.GameState
import com.patapet.data.PetState
import com.patapet.data.PetType
import com.patapet.data.ShopCatalog

// 시간에 따른 스탯 변화와 성장
object StatEngine {
    // 업데이트 결과 (진화, 기상)
    data class UpdateResult(
        val evolvedToStage: Int? = null,
        val woke: Boolean = false
    )

    // 지난 시간만큼 스탯 반영
    fun update(state: GameState, now: Long = System.currentTimeMillis()): UpdateResult {
        val pet = state.pet ?: return UpdateResult()
        val elapsedMs = (now - pet.lastUpdate).coerceAtLeast(0)
        pet.lastUpdate = now
        var remaining = elapsedMs / 60000.0 * GameConfig.TIME_SCALE
        if (remaining <= 0) return UpdateResult()

        val mods = ShopCatalog.modifiersFor(state.placedFurniture)
        var evolved: Int? = null
        var woke = false

        while (remaining > 0) {
            val dt = minOf(1.0, remaining)
            remaining -= dt

            val r = step(pet, dt, mods)
            if (r.woke) woke = true
            if (r.evolvedToStage != null) {
                evolved = r.evolvedToStage
                state.collection.add(PetType.collectionKey(pet.type, pet.stage))
            }
        }
        return UpdateResult(evolved, woke)
    }

    // 저장 데이터는 그대로 두고 현재 상태 계산 (알림용)
    fun project(state: GameState, now: Long = System.currentTimeMillis()): PetState? {
        val pet = state.pet ?: return null
        val copy = pet.copy()
        val temp = state.copy(pet = copy, collection = state.collection.toMutableSet())
        update(temp, now)
        return copy
    }

    // 1분 단위 계산
    private fun step(pet: PetState, minutes: Double, mods: com.patapet.data.Modifiers): UpdateResult {
        var woke = false
        val decayFactor = if (pet.sleeping) GameConfig.SLEEP_DECAY_FACTOR else 1.0

        pet.fullness -= GameConfig.FULLNESS_DECAY_PER_MIN * mods.fullnessDecay * decayFactor * minutes
        pet.happiness -= GameConfig.HAPPINESS_DECAY_PER_MIN * mods.happinessDecay * decayFactor * minutes
        pet.cleanliness -= GameConfig.CLEANLINESS_DECAY_PER_MIN * mods.cleanlinessDecay * decayFactor * minutes

        if (pet.sleeping) {
            pet.fatigue -= GameConfig.FATIGUE_RECOVER_PER_MIN * mods.sleepRecover * minutes
            if (pet.fatigue <= 0.0) {
                pet.sleeping = false
                woke = true
            }
        } else {
            pet.fatigue += GameConfig.FATIGUE_GAIN_PER_MIN * mods.fatigueGain * minutes
        }
        pet.clampStats()

        var evolved: Int? = null
        if (!pet.isAdult) {
            val care = pet.careScore
            if (care >= GameConfig.MIN_CARE_FOR_GROWTH) {
                pet.growth += (100.0 / GameConfig.MINUTES_PER_STAGE) * (care / 100.0) * minutes
            }
            if (pet.growth >= 100.0) {
                pet.stage += 1
                pet.growth = if (pet.isAdult) 100.0 else 0.0
                evolved = pet.stage
            }
        }
        return UpdateResult(evolved, woke)
    }
}
