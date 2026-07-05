package com.deepshare.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deepshare.app.data.Comment
import com.deepshare.app.data.Community
import com.deepshare.app.data.Plan
import com.deepshare.app.data.Post
import com.deepshare.app.data.Repository
import com.deepshare.app.data.Session
import com.deepshare.app.data.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val session = Session(app)

    var currentUser by mutableStateOf<User?>(null)
        private set
    var feed by mutableStateOf<List<Post>>(emptyList())
        private set
    var comments by mutableStateOf<List<Comment>>(emptyList())
        private set
    var communities by mutableStateOf<List<Community>>(emptyList())
        private set
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var info by mutableStateOf<String?>(null)

    val activePlan: Plan get() = currentUser?.activePlan ?: Plan.FREE

    init {
        // Auto-restore sesi
        session.username?.let { uname ->
            viewModelScope.launch {
                runCatching { Repository.getUser(uname) }
                    .onSuccess { currentUser = it }
            }
        }
    }

    fun login(username: String, password: String, onOk: () -> Unit) = launchOp {
        val u = Repository.login(username, password)
        currentUser = u
        session.username = u.username
        withContext(Dispatchers.Main) { onOk() }
    }

    fun register(username: String, password: String, onOk: () -> Unit) = launchOp {
        val u = Repository.register(username, password)
        currentUser = u
        session.username = u.username
        withContext(Dispatchers.Main) { onOk() }
    }

    fun logout() {
        session.logout()
        currentUser = null
    }

    fun refreshFeed() = launchOp {
        feed = Repository.loadFeed(currentUser?.username)
    }

    fun toggleLike(post: Post) {
        val me = currentUser?.username ?: return
        viewModelScope.launch {
            runCatching {
                val liked = Repository.toggleLike(post.id, me)
                feed = feed.map {
                    if (it.id == post.id)
                        it.copy(likedByMe = liked, likeCount = it.likeCount + if (liked) 1 else -1)
                    else it
                }
            }.onFailure { error = it.message }
        }
    }

    fun loadComments(postId: String) = launchOp {
        comments = Repository.loadComments(postId)
    }

    fun addComment(postId: String, text: String) {
        val me = currentUser?.username ?: return
        launchOp {
            Repository.addComment(postId, me, text)
            comments = Repository.loadComments(postId)
        }
    }

    fun postText(title: String, text: String, onOk: () -> Unit) {
        val me = currentUser ?: return
        launchOp {
            Repository.createTextPost(me, title, text)
            withContext(Dispatchers.Main) { onOk() }
        }
    }

    fun postImage(title: String, text: String, bytes: ByteArray, ext: String, onOk: () -> Unit) {
        val me = currentUser ?: return
        launchOp {
            Repository.createImagePost(me, title, text, bytes, ext)
            withContext(Dispatchers.Main) { onOk() }
        }
    }

    fun postVideo(title: String, text: String, stream: java.io.InputStream, length: Long, ext: String, onOk: () -> Unit) {
        val me = currentUser ?: return
        launchOp {
            Repository.createVideoPost(me, title, text, stream, length, ext)
            withContext(Dispatchers.Main) { onOk() }
        }
    }

    fun activatePlan(plan: Plan, isTrial: Boolean) {
        val me = currentUser ?: return
        launchOp {
            currentUser = Repository.activatePlan(me.username, plan, isTrial)
            info = if (isTrial) "Free trial ${plan.title} aktif ${plan.trialDays} hari!"
            else "Paket ${plan.title} aktif! Gelar: ${plan.badge}"
        }
    }

    fun loadCommunities() = launchOp {
        communities = Repository.loadCommunities()
    }

    fun createCommunity(name: String, isGroup: Boolean) {
        val me = currentUser ?: return
        launchOp {
            Repository.createCommunity(me, name, isGroup)
            communities = Repository.loadCommunities()
        }
    }

    private fun launchOp(block: suspend () -> Unit) {
        viewModelScope.launch {
            loading = true; error = null
            runCatching { withContext(Dispatchers.IO) { block() } }
                .onFailure { error = it.message ?: "Terjadi kesalahan" }
            loading = false
        }
    }
}
