package com.pengxh.controller.app

import android.app.Application
import com.pengxh.controller.app.utils.AppConfig

class TaskControllerApplication : Application() {

    companion object {
        private lateinit var application: TaskControllerApplication

        fun get(): TaskControllerApplication = application

        internal fun initApplication(app: TaskControllerApplication) {
            application = app
        }
    }

    override fun onCreate() {
        super.onCreate()
        initApplication(this)
        AppConfig.initialize(this)
    }
}