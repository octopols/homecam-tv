package com.octopols.homecam

import android.app.Application

/**
 * Owns the [AppContainer] for the process lifetime.
 *
 * Snapshot polling and health probing start here rather than in the activity so they survive the
 * activity being recreated — which happens on a TV more often than on a phone, because the system
 * reclaims a backgrounded app aggressively and restores it when the viewer comes back.
 */
class HomeCamApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }
}
