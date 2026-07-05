package com.deepshare.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Paket langganan Stripe.
 * amountCents = harga dalam sen USD.
 * badge = gelar yang tampil di samping nama channel.
 * recommendMultiplier = bobot rekomendasi di feed.
 * adPolicy menjelaskan pengurangan iklan.
 */
enum class Plan(
    val title: String,
    val amountCents: Long,
    val badge: String?,
    val badgeColor: Long,
    val recommendMultiplier: Double,
    val homeBoostPerHour: Int,      // video muncul N kali ekstra di beranda per jam
    val removedAdsPerDay: Int,      // -1 = semua iklan hilang
    val removedAdsPerHour: Int,
    val canCommunity: Boolean,
    val trialDays: Int,
    val desc: String,
) {
    FREE("Gratis", 0, null, 0xFF9E9E9E, 1.0, 0, 0, 0, false, 0,
        "Akun dasar dengan iklan penuh"),
    STANDARD("Standard", 23, "Standard", 0xFF78909C, 1.0, 0, 1, 0, false, 0,
        "Gelar Standard • channel & video direkomendasikan ke atas • hapus 1 iklan per hari"),
    MODEL("Model", 100, "Axe", 0xFF7E57C2, 20.0, 0, 0, 3, false, 0,
        "Gelar Axe • rekomendasi 20x lipat dari Standard • hapus 3 iklan per jam"),
    PRO("Pro", 500, "Platinum", 0xFF29B6F6, 100.0, 2, -1, -1, true, 0,
        "Gelar Platinum • rekomendasi 100x lipat • video muncul 2x/jam di beranda orang • tanpa iklan • buat komunitas & grup"),
    RICH("Rich 1", 2000, "Golden", 0xFFFFB300, 100000.0, 2000, -1, -1, true, 3,
        "Free trial 3 hari • semua fitur x1000 dari Pro • gelar Golden");

    val adsRemoved: Boolean get() = removedAdsPerDay == -1
}

enum class PostType { VIDEO, TEXT, IMAGE }

data class User(
    val username: String,
    val passwordHash: String,
    val salt: String,
    val plan: Plan = Plan.FREE,
    val planExpiresAt: Long = 0L,
    val trialUsed: Boolean = false,
    val createdAt: Long = 0L,
) {
    val activePlan: Plan
        get() = if (plan != Plan.FREE && planExpiresAt > System.currentTimeMillis()) plan else Plan.FREE

    fun toJson(): JSONObject = JSONObject().apply {
        put("username", username)
        put("passwordHash", passwordHash)
        put("salt", salt)
        put("plan", plan.name)
        put("planExpiresAt", planExpiresAt)
        put("trialUsed", trialUsed)
        put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = User(
            username = o.getString("username"),
            passwordHash = o.getString("passwordHash"),
            salt = o.getString("salt"),
            plan = runCatching { Plan.valueOf(o.optString("plan", "FREE")) }.getOrDefault(Plan.FREE),
            planExpiresAt = o.optLong("planExpiresAt", 0L),
            trialUsed = o.optBoolean("trialUsed", false),
            createdAt = o.optLong("createdAt", 0L),
        )
    }
}

data class Post(
    val id: String,
    val type: PostType,
    val title: String,
    val text: String,
    val mediaKey: String,          // object key di bucket (kosong untuk TEXT)
    val author: String,
    val authorPlan: Plan,
    val createdAt: Long,
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val likedByMe: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.name)
        put("title", title)
        put("text", text)
        put("mediaKey", mediaKey)
        put("author", author)
        put("authorPlan", authorPlan.name)
        put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = Post(
            id = o.getString("id"),
            type = runCatching { PostType.valueOf(o.getString("type")) }.getOrDefault(PostType.TEXT),
            title = o.optString("title"),
            text = o.optString("text"),
            mediaKey = o.optString("mediaKey"),
            author = o.optString("author"),
            authorPlan = runCatching { Plan.valueOf(o.optString("authorPlan", "FREE")) }.getOrDefault(Plan.FREE),
            createdAt = o.optLong("createdAt"),
        )
    }
}

data class Comment(
    val id: String,
    val postId: String,
    val author: String,
    val text: String,
    val createdAt: Long,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("postId", postId); put("author", author)
        put("text", text); put("createdAt", createdAt)
    }
    companion object {
        fun fromJson(o: JSONObject) = Comment(
            o.getString("id"), o.getString("postId"), o.optString("author"),
            o.optString("text"), o.optLong("createdAt"))
    }
}

data class Community(
    val id: String,
    val name: String,
    val isGroup: Boolean,
    val owner: String,
    val createdAt: Long,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("isGroup", isGroup)
        put("owner", owner); put("createdAt", createdAt)
    }
    companion object {
        fun fromJson(o: JSONObject) = Community(
            o.getString("id"), o.optString("name"), o.optBoolean("isGroup"),
            o.optString("owner"), o.optLong("createdAt"))
    }
}

fun jsonArrayOfStrings(arr: JSONArray): MutableList<String> =
    MutableList(arr.length()) { arr.getString(it) }
