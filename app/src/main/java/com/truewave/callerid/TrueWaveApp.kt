package com.truewave.callerid

import android.app.Application
import com.truewave.callerid.service.PostCallNotifier
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class TrueWaveApp : Application() {

    @Inject
    lateinit var postCallNotifier: PostCallNotifier

    override fun onCreate() {
        super.onCreate()
        postCallNotifier.ensureChannels()
    }
}
