package com.patapet.data

// 게임 밸런스 수치 모음
object GameConfig {
    // 시간 배율
    const val TIME_SCALE = 1.0

    // 분당 스탯 변화량
    const val FULLNESS_DECAY_PER_MIN = 0.5
    const val HAPPINESS_DECAY_PER_MIN = 0.4
    const val CLEANLINESS_DECAY_PER_MIN = 0.3
    const val FATIGUE_GAIN_PER_MIN = 0.3
    const val FATIGUE_RECOVER_PER_MIN = 2.0
    const val SLEEP_DECAY_FACTOR = 0.5

    // 성장
    const val MINUTES_PER_STAGE = 60.0
    const val MIN_CARE_FOR_GROWTH = 30.0
    const val MAX_STAGE = 3

    // 알림 기준
    const val WARN_LOW = 30.0
    const val WARN_FATIGUE_HIGH = 70.0
    const val WARN_RESET_MARGIN = 10.0

    // 골드/상호작용
    const val START_GOLD = 300
    const val BATH_COST = 20
    const val PAT_COOLDOWN_MS = 1500L
    const val PLAY_MAX_FATIGUE = 80.0
    const val SLEEP_MIN_FATIGUE = 20.0

    // 처음 스탯
    const val INITIAL_STAT = 80.0
    const val INITIAL_FATIGUE = 10.0
}
