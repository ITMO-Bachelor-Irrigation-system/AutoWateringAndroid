package com.example.irrigation_system

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.example.irrigation_system.ui.theme.Irrigation_systemTheme
import java.util.Locale

private const val LANGUAGE_KEY = "language"

enum class AppLanguage(val tag: String, val label: String) {
    RUSSIAN("ru", "Русский"),
    ENGLISH("en", "English");

    fun select(context: Context) {
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .edit().putString(LANGUAGE_KEY, tag).apply()
    }

    companion object {
        fun selected(context: Context): AppLanguage {
            val tag = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
                .getString(LANGUAGE_KEY, null)
            return entries.firstOrNull { it.tag == tag } ?: RUSSIAN
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) {
        val locale = Locale.forLanguageTag(AppLanguage.selected(base).tag)
        val configuration = Configuration().apply { setLocale(locale) }
        super.attachBaseContext(base.createConfigurationContext(configuration))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, 0xFF26352C.toInt()),
        )
        setContent {
            val repository = remember { LocalIrrigationRepository(applicationContext) }
            val language = remember { AppLanguage.selected(this) }
            val changeLanguage: (AppLanguage) -> Unit = { selected ->
                if (selected != language) {
                    selected.select(this)
                    recreate()
                }
            }
            Irrigation_systemTheme {
                val account = repository.account
                if (account == null) AccessScreens(repository, language, changeLanguage)
                else GardenApp(account, repository, language, changeLanguage)
            }
        }
    }
}
