// The Car App Library's newer header object needs a newer host than the simple title setters.
@file:Suppress("DEPRECATION")

package com.cartube.app

import android.os.Handler
import android.os.Looper
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.auth.api.identity.Identity
import java.util.concurrent.Executors

/** The menu of the signed-in person's lists. */
class LibraryScreen(carContext: CarContext, private val browser: YouTubeBrowser) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val list = ItemList.Builder()
        listOf(
            YouTubeLibrary.Kind.SUBSCRIPTIONS to R.string.library_subscriptions,
            YouTubeLibrary.Kind.PLAYLISTS to R.string.library_playlists,
            YouTubeLibrary.Kind.LIKED to R.string.library_liked
        ).forEach { (kind, name) ->
            val title = carContext.getString(name)
            list.addItem(
                Row.Builder()
                    .setTitle(title)
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(LibraryListScreen(carContext, browser, kind, title))
                    }
                    .build()
            )
        }
        return ListTemplate.Builder()
            .setTitle(carContext.getString(R.string.library_title))
            .setHeaderAction(Action.BACK)
            .setSingleList(list.build())
            .build()
    }
}

/** One of the lists, shown a few rows at a time as the car allows. */
class LibraryListScreen(
    carContext: CarContext,
    private val browser: YouTubeBrowser,
    private val kind: YouTubeLibrary.Kind,
    private val title: String
) : Screen(carContext) {

    private val handler = Handler(Looper.getMainLooper())
    private val network = Executors.newSingleThreadExecutor()
    private val entries = mutableListOf<YouTubeLibrary.Entry>()
    private var nextPage: String? = null
    private var offset = 0
    private var loading = true
    private var problem: String? = null
    private var closed = false

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                closed = true
                network.shutdownNow()
            }
        })
        load(null)
    }

    override fun onGetTemplate(): Template {
        val template = ListTemplate.Builder().setTitle(title).setHeaderAction(Action.BACK)
        if (loading) return template.setLoading(true).build()

        val list = ItemList.Builder()
        list.setNoItemsMessage(problem ?: carContext.getString(R.string.library_empty))
        // One row is kept free for "more".
        val size = (rowLimit() - 1).coerceAtLeast(1)
        entries.drop(offset).take(size).forEach { entry ->
            val row = Row.Builder().setTitle(entry.title).setOnClickListener {
                browser.load(entry.url)
                screenManager.popToRoot()
            }
            if (entry.subtitle.isNotEmpty()) row.addText(entry.subtitle)
            list.addItem(row.build())
        }
        if (offset + size < entries.size || nextPage != null) {
            list.addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.library_more))
                    .setOnClickListener { showMore(size) }
                    .build()
            )
        }
        return template.setSingleList(list.build()).build()
    }

    private fun rowLimit(): Int =
        if (carContext.carAppApiLevel >= 2) {
            carContext.getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
        } else {
            6
        }

    private fun showMore(size: Int) {
        offset += size
        val page = nextPage
        if (offset >= entries.size && page != null) load(page)
        invalidate()
    }

    private fun load(page: String?) {
        loading = true
        problem = null
        if (!GoogleAccount.isConnected(carContext)) {
            fail(carContext.getString(R.string.library_connect_first))
            return
        }
        // Silent when access was already granted; otherwise only the phone can ask.
        Identity.getAuthorizationClient(carContext)
            .authorize(GoogleAccount.request())
            .addOnSuccessListener { result ->
                val token = result.accessToken
                if (closed) return@addOnSuccessListener
                if (result.hasResolution() || token == null) {
                    fail(carContext.getString(R.string.library_connect_first))
                    return@addOnSuccessListener
                }
                network.execute {
                    val answer = YouTubeLibrary.fetch(token, kind, page)
                    handler.post { if (!closed) show(answer) }
                }
            }
            .addOnFailureListener {
                if (!closed) fail(carContext.getString(R.string.library_connect_first))
            }
    }

    private fun show(answer: YouTubeLibrary.Result) {
        when (answer) {
            is YouTubeLibrary.Result.Loaded -> {
                entries += answer.page.entries
                nextPage = answer.page.next
                loading = false
                invalidate()
            }
            is YouTubeLibrary.Result.Failed ->
                fail(carContext.getString(R.string.library_failed, answer.reason))
        }
    }

    private fun fail(message: String) {
        loading = false
        nextPage = null
        offset = 0
        entries.clear()
        problem = message
        invalidate()
    }
}
