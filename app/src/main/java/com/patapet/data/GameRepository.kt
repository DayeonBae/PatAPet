package com.patapet.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

// 게임 데이터 저장/불러오기
object GameRepository {
    private const val PREFS = "pat_a_pet"
    private const val KEY_STATE = "state"

    @Volatile
    private var cached: GameState? = null

    // 게임 데이터 가져오기
    fun get(context: Context): GameState {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val loaded = loadFromDisk(context)
            cached = loaded
            return loaded
        }
    }

    // 저장
    fun save(context: Context) {
        val s = cached ?: return
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_STATE, toJson(s).toString()).apply()
    }

    // 초기화
    fun reset(context: Context) {
        cached = GameState()
        save(context)
    }

    // 저장된 데이터 읽기
    fun loadFromDisk(context: Context): GameState {
        val json = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_STATE, null) ?: return GameState()
        return try {
            fromJson(JSONObject(json))
        } catch (e: Exception) {
            GameState()
        }
    }

    // JSON 변환
    private fun toJson(s: GameState): JSONObject = JSONObject().apply {
        put("gold", s.gold)
        s.pet?.let { put("pet", petToJson(it)) }
        put("inventory", JSONObject().apply { s.inventory.forEach { (k, v) -> put(k, v) } })
        put("ownedFurniture", JSONArray(s.ownedFurniture.toList()))
        put("placedFurniture", JSONArray(s.placedFurniture.toList()))
        put("collection", JSONArray(s.collection.toList()))
        put("warnedStats", JSONArray(s.warnedStats.toList()))
        put("graduates", JSONArray().apply {
            s.graduates.forEach { g ->
                put(JSONObject().apply {
                    put("name", g.name); put("type", g.type.name)
                    put("adoptedAt", g.adoptedAt); put("graduatedAt", g.graduatedAt)
                })
            }
        })
        put("notificationsEnabled", s.notificationsEnabled)
        put("adultNoticeShown", s.adultNoticeShown)
        put("tutorialSeen", s.tutorialSeen)
    }

    private fun petToJson(p: PetState) = JSONObject().apply {
        put("type", p.type.name); put("name", p.name)
        put("stage", p.stage); put("growth", p.growth)
        put("fullness", p.fullness); put("happiness", p.happiness)
        put("cleanliness", p.cleanliness); put("fatigue", p.fatigue)
        put("sleeping", p.sleeping)
        put("adoptedAt", p.adoptedAt); put("lastUpdate", p.lastUpdate)
    }

    private fun fromJson(o: JSONObject): GameState {
        val state = GameState(
            gold = o.optInt("gold", GameConfig.START_GOLD),
            notificationsEnabled = o.optBoolean("notificationsEnabled", true),
            adultNoticeShown = o.optBoolean("adultNoticeShown", false),
            tutorialSeen = o.optBoolean("tutorialSeen", false)
        )
        o.optJSONObject("pet")?.let { state.pet = petFromJson(it) }
        o.optJSONObject("inventory")?.let { inv ->
            inv.keys().forEach { k -> state.inventory[k] = inv.optInt(k) }
        }
        state.ownedFurniture.addAll(o.optJSONArray("ownedFurniture").toStringList())
        state.placedFurniture.addAll(o.optJSONArray("placedFurniture").toStringList())
        state.collection.addAll(o.optJSONArray("collection").toStringList())
        state.warnedStats.addAll(o.optJSONArray("warnedStats").toStringList())
        o.optJSONArray("graduates")?.let { arr ->
            for (i in 0 until arr.length()) {
                val g = arr.getJSONObject(i)
                state.graduates.add(
                    GraduateRecord(
                        g.getString("name"), PetType.valueOf(g.getString("type")),
                        g.optLong("adoptedAt"), g.optLong("graduatedAt")
                    )
                )
            }
        }
        return state
    }

    private fun petFromJson(o: JSONObject) = PetState(
        type = PetType.valueOf(o.getString("type")),
        name = o.getString("name"),
        stage = o.optInt("stage", 1),
        growth = o.optDouble("growth", 0.0),
        fullness = o.optDouble("fullness", GameConfig.INITIAL_STAT),
        happiness = o.optDouble("happiness", GameConfig.INITIAL_STAT),
        cleanliness = o.optDouble("cleanliness", GameConfig.INITIAL_STAT),
        fatigue = o.optDouble("fatigue", GameConfig.INITIAL_FATIGUE),
        sleeping = o.optBoolean("sleeping", false),
        adoptedAt = o.optLong("adoptedAt", System.currentTimeMillis()),
        lastUpdate = o.optLong("lastUpdate", System.currentTimeMillis())
    )

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).map { getString(it) }
    }
}
