package com.patapet.data

import android.content.Context
import androidx.annotation.DrawableRes
import com.patapet.R

// 펫 종류와 단계별 이미지
enum class PetType(
    val displayName: String,
    @DrawableRes val stageImages: IntArray
) {
    FOX("여우", intArrayOf(R.drawable.pet_fox_1, R.drawable.pet_fox_2, R.drawable.pet_fox_3)),
    CAT("고양이", intArrayOf(R.drawable.pet_cat_1, R.drawable.pet_cat_2, R.drawable.pet_cat_3)),
    DOG("강아지", intArrayOf(R.drawable.pet_dog_1, R.drawable.pet_dog_2, R.drawable.pet_dog_3)),
    HAMSTER("햄스터", intArrayOf(R.drawable.pet_hamster_1, R.drawable.pet_hamster_2, R.drawable.pet_hamster_3));

    // 단계별 이미지
    @DrawableRes
    fun imageFor(stage: Int): Int = stageImages[(stage - 1).coerceIn(0, stageImages.size - 1)]

    // 엎드려 자는 이미지 (없으면 0)
    fun sleepImageFor(context: Context, stage: Int): Int {
        val base = context.resources.getResourceEntryName(imageFor(stage))
        return context.resources.getIdentifier("${base}_sleep", "drawable", context.packageName)
    }

    // 눈 감은 이미지 (없으면 0)
    fun blinkImageFor(context: Context, stage: Int): Int {
        val base = context.resources.getResourceEntryName(imageFor(stage))
        return context.resources.getIdentifier("${base}_blink", "drawable", context.packageName)
    }

    companion object {
        // 단계 이름
        val STAGE_NAMES = arrayOf("아기", "어린이", "어른")
        fun stageName(stage: Int) = STAGE_NAMES[(stage - 1).coerceIn(0, 2)]
        // 도감 저장용 키
        fun collectionKey(type: PetType, stage: Int) = "${type.name}_$stage"
    }
}
