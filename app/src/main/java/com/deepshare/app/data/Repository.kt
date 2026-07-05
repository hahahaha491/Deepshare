package com.deepshare.app.data

import com.deepshare.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import kotlin.math.ln

/**
 * Repository utama: user, post, comment, like, community — semuanya
 * disimpan sebagai objek JSON di bucket EUDataVault (S3-compatible).
 *
 * Video  -> bucket videossa (media + database JSON di prefix db/)
 * Gambar -> bucket imagelabsshare
 */
object Repository {

    val videoBucket = S3Client(
        BuildConfig.EUDV_ENDPOINT, BuildConfig.EUDV_REGION,
        BuildConfig.EUDV_VIDEO_BUCKET,
        BuildConfig.EUDV_VIDEO_ACCESS_KEY, BuildConfig.EUDV_VIDEO_SECRET,
    )

    val imageBucket = S3Client(
        BuildConfig.EUDV_ENDPOINT, BuildConfig.EUDV_REGION,
        BuildConfig.EUDV_IMAGE_BUCKET,
        BuildConfig.EUDV_IMAGE_ACCESS_KEY, BuildConfig.EUDV_IMAGE_SECRET,
    )

    // Database JSON hidup di bucket video, prefix db/
    private val db get() = videoBucket

    // ---------------- Auth ----------------

    suspend fun register(username: String, password: String): User = withContext(Dispatchers.IO) {
        val uname = username.trim().lowercase()
        require(uname.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            "Username 3-24 karakter: huruf kecil, angka, underscore"
        }
        require(password.length >= 6) { "Password minimal 6 karakter" }
        if (db.getObject(userKey(uname)) != null) throw Exception("Username sudah dipakai")
        val salt = randomHex(16)
        val user = User(
            username = uname,
            passwordHash = hashPassword(password, salt),
            salt = salt,
            createdAt = System.currentTimeMillis(),
        )
        db.putObject(userKey(uname), user.toJson().toString().toByteArray(), "application/json")
        user
    }

    suspend fun login(username: String, password: String): User = withContext(Dispatchers.IO) {
        val uname = username.trim().lowercase()
        val bytes = db.getObject(userKey(uname)) ?: throw Exception("Username tidak ditemukan")
        val user = User.fromJson(JSONObject(String(bytes)))
        if (hashPassword(password, user.salt) != user.passwordHash) {
            throw Exception("Password salah")
        }
        user
    }

    suspend fun getUser(username: String): User? = withContext(Dispatchers.IO) {
        db.getObject(userKey(username))?.let { User.fromJson(JSONObject(String(it))) }
    }

    suspend fun saveUser(user: User) = withContext(Dispatchers.IO) {
        db.putObject(userKey(user.username), user.toJson().toString().toByteArray(), "application/json")
    }

    /** Aktifkan paket (setelah bayar Stripe sukses, atau trial Rich). */
    suspend fun activatePlan(username: String, plan: Plan, isTrial: Boolean): User {
        val user = getUser(username) ?: throw Exception("User tidak ditemukan")
        val duration = if (isTrial) plan.trialDays * 24 * 3600_000L else 30L * 24 * 3600_000L
        val updated = user.copy(
            plan = plan,
            planExpiresAt = System.currentTimeMillis() + duration,
            trialUsed = user.trialUsed || isTrial,
        )
        saveUser(updated)
        return updated
    }

    // ---------------- Posts ----------------

    suspend fun createTextPost(author: User, title: String, text: String): Post =
        createPost(author, PostType.TEXT, title, text, "")

    suspend fun createImagePost(author: User, title: String, text: String, imageBytes: ByteArray, ext: String): Post =
        withContext(Dispatchers.IO) {
            val key = "images/${UUID.randomUUID()}.$ext"
            imageBucket.putObject(key, imageBytes, if (ext == "png") "image/png" else "image/jpeg")
            createPost(author, PostType.IMAGE, title, text, key)
        }

    suspend fun createVideoPost(
        author: User, title: String, text: String,
        stream: java.io.InputStream, length: Long, ext: String,
    ): Post = withContext(Dispatchers.IO) {
        val key = "videos/${UUID.randomUUID()}.$ext"
        videoBucket.putObjectStream(key, stream, length, "video/$ext")
        createPost(author, PostType.VIDEO, title, text, key)
    }

    private suspend fun createPost(author: User, type: PostType, title: String, text: String, mediaKey: String): Post =
        withContext(Dispatchers.IO) {
            val post = Post(
                id = UUID.randomUUID().toString(),
                type = type,
                title = title,
                text = text,
                mediaKey = mediaKey,
                author = author.username,
                authorPlan = author.activePlan,
                createdAt = System.currentTimeMillis(),
            )
            db.putObject(postKey(post.id), post.toJson().toString().toByteArray(), "application/json")
            post
        }

    /**
     * Feed beranda ala YouTube dengan ranking:
     * score = (1 + likes*2 + comments) * recommendMultiplier(paket author) * recency
     * Paket Pro/Rich mendapat homeBoost tambahan.
     */
    suspend fun loadFeed(me: String?): List<Post> = withContext(Dispatchers.IO) {
        val keys = db.listKeys("db/posts/").filter { it.endsWith(".json") }
        val posts = coroutineScope {
            keys.map { k ->
                async {
                    runCatching {
                        db.getObject(k)?.let { Post.fromJson(JSONObject(String(it))) }
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }
        // counts
        val enriched = coroutineScope {
            posts.map { p ->
                async {
                    val likes = runCatching { db.listKeys("db/likes/${p.id}/").size }.getOrDefault(0)
                    val comments = runCatching { db.listKeys("db/comments/${p.id}/").size }.getOrDefault(0)
                    val liked = me != null && runCatching {
                        db.getObject("db/likes/${p.id}/$me.json") != null
                    }.getOrDefault(false)
                    p.copy(likeCount = likes, commentCount = comments, likedByMe = liked)
                }
            }.awaitAll()
        }
        enriched.sortedByDescending { rankScore(it) }
    }

    fun rankScore(p: Post): Double {
        val ageHours = (System.currentTimeMillis() - p.createdAt) / 3600_000.0
        val recency = 1.0 / (1.0 + ageHours / 24.0)
        val engagement = 1.0 + p.likeCount * 2.0 + p.commentCount
        val boost = p.authorPlan.recommendMultiplier + p.authorPlan.homeBoostPerHour
        // log-damping supaya multiplier x1000 tidak membuat feed 100% satu channel
        return engagement * recency * (1.0 + ln(1.0 + boost))
    }

    fun mediaUrl(post: Post): String = when (post.type) {
        PostType.VIDEO -> videoBucket.presignedGetUrl(post.mediaKey)
        PostType.IMAGE -> imageBucket.presignedGetUrl(post.mediaKey)
        PostType.TEXT -> ""
    }

    // ---------------- Likes ----------------

    suspend fun toggleLike(postId: String, username: String): Boolean = withContext(Dispatchers.IO) {
        val key = "db/likes/$postId/$username.json"
        if (db.getObject(key) != null) {
            db.deleteObject(key); false
        } else {
            db.putObject(key, """{"at":${System.currentTimeMillis()}}""".toByteArray(), "application/json")
            true
        }
    }

    // ---------------- Comments ----------------

    suspend fun addComment(postId: String, author: String, text: String): Comment =
        withContext(Dispatchers.IO) {
            val c = Comment(UUID.randomUUID().toString(), postId, author, text, System.currentTimeMillis())
            db.putObject("db/comments/$postId/${c.id}.json", c.toJson().toString().toByteArray(), "application/json")
            c
        }

    suspend fun loadComments(postId: String): List<Comment> = withContext(Dispatchers.IO) {
        val keys = db.listKeys("db/comments/$postId/")
        coroutineScope {
            keys.map { k ->
                async {
                    runCatching {
                        db.getObject(k)?.let { Comment.fromJson(JSONObject(String(it))) }
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull().sortedBy { it.createdAt }
        }
    }

    // ---------------- Communities (Pro/Rich) ----------------

    suspend fun createCommunity(owner: User, name: String, isGroup: Boolean): Community =
        withContext(Dispatchers.IO) {
            require(owner.activePlan.canCommunity) { "Fitur komunitas hanya untuk paket Pro & Rich" }
            val c = Community(UUID.randomUUID().toString(), name, isGroup, owner.username, System.currentTimeMillis())
            db.putObject("db/communities/${c.id}.json", c.toJson().toString().toByteArray(), "application/json")
            c
        }

    suspend fun loadCommunities(): List<Community> = withContext(Dispatchers.IO) {
        val keys = db.listKeys("db/communities/")
        coroutineScope {
            keys.map { k ->
                async {
                    runCatching {
                        db.getObject(k)?.let { Community.fromJson(JSONObject(String(it))) }
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull().sortedByDescending { it.createdAt }
        }
    }

    // ---------------- Helpers ----------------

    private fun userKey(username: String) = "db/users/$username.json"
    private fun postKey(id: String) = "db/posts/$id.json"

    fun hashPassword(password: String, salt: String): String =
        S3Client.hex(MessageDigest.getInstance("SHA-256").digest("$salt:$password".toByteArray()))

    private fun randomHex(bytes: Int): String {
        val b = ByteArray(bytes); SecureRandom().nextBytes(b)
        return S3Client.hex(b)
    }
}
