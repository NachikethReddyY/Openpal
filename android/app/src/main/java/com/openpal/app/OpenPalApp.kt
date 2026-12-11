package com.openpal.app

import android.app.Application
import com.openpal.app.data.AppCatalog
import com.openpal.app.data.Store

class OpenPalApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        AppCatalog.init(this)
    }
}
