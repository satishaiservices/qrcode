package `in`.satishyadav.sanket

import android.app.Application
import `in`.satishyadav.sanket.data.SanketDatabase
import `in`.satishyadav.sanket.data.preferences.UserPreferencesManager

class SanketApplication : Application() {
    lateinit var preferencesManager: UserPreferencesManager
        private set

    val database: SanketDatabase by lazy {
        SanketDatabase.getInstance(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        preferencesManager = UserPreferencesManager(applicationContext)
    }
}
