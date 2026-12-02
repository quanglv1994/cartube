package com.cartube.app

import android.content.Intent
import androidx.car.app.AppManager
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class CartubeSession : Session() {

    override fun onCreateScreen(intent: Intent): Screen {
        val browser = YouTubeBrowser(carContext)
        val screen = PlayerScreen(carContext, browser)
        val renderer = SurfaceRenderer(carContext, browser, screen)
        screen.onToggleControls = renderer::toggleControls
        val playback = PlaybackSession(carContext, browser)

        carContext.getCarService(AppManager::class.java).setSurfaceCallback(renderer)

        val onLink: (String) -> Unit = { browser.load(it) }
        LinkInbox.attach(onLink)

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                LinkInbox.detach(onLink)
                playback.release()
                renderer.release()
                browser.release()
            }
        })

        return screen
    }
}
