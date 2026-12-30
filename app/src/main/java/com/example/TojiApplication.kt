package com.example

import android.app.Application
import com.example.data.local.TojiDatabase
import com.example.data.local.TojiRepository
import com.example.data.remote.GitHubModuleLoader
import com.example.data.remote.NetworkMonitor
import com.example.data.storage.LocalStorageProvider
import com.example.data.storage.SafStorageProvider

class AppContainer(application: Application) {
    val database: TojiDatabase = TojiDatabase.getInstance(application)
    val repository: TojiRepository = TojiRepository(database)
    val localStorage: LocalStorageProvider = LocalStorageProvider(application).also {
        it.ensureWorkspaceDir()
    }
    val safStorage: SafStorageProvider = SafStorageProvider(application)
    val networkMonitor: NetworkMonitor = NetworkMonitor(application)
    val gitHubModuleLoader: GitHubModuleLoader = GitHubModuleLoader()
}

class TojiApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
