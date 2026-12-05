package com.instabot.app

import android.app.Application
import com.instabot.app.data.db.InstaBotDatabase
import com.instabot.app.data.repository.ReelsTrackerRepository

class InstaBotApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Initialize local database & repository
        InstaBotDatabase.getInstance(this)
        ReelsTrackerRepository.getInstance(this)
    }
}
