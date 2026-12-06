package com.example.campuspass

import android.app.Application
import com.example.campuspass.data.AppContainer

/** Starts once when the app launches and gives the repositories access to the app context. */
class CampusPassApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
    }
}
