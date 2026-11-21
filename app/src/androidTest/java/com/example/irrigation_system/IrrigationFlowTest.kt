package com.example.irrigation_system

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class IrrigationFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun signOut() {
        compose.activityRule.scenario.onActivity {
            AppLanguage.RUSSIAN.select(it)
            LocalIrrigationRepository(it).signOut()
        }
        compose.activityRule.scenario.recreate()
    }

    @Test
    fun registerAddPlantAndSaveWateringHistory() {
        val email = "test-${UUID.randomUUID().toString().take(8)}@example.com"
        val password = "demo123456"
        click("Создать аккаунт")
        enter("Ваше имя", "Алёна Ёлкина")
        enter("Электронная почта", email)
        enter("Пароль", password)
        click("Зарегистрироваться")
        waitFor("Мои растения")

        click("Добавить растение")
        enter("Название", "Мята")
        enter("Вид (необязательно)", "Мята перечная")
        click("Сохранить растение")
        click("По расписанию")
        click("Добавить время полива")
        click("Пн")
        click("Готово")
        click("Сохранить настройки")
        compose.onNodeWithText("Настройки сохранены.").performScrollTo().assertIsDisplayed()

        click("Запустить полив")
        click("Запустить")
        click("Остановить полив")
        compose.onNodeWithContentDescription("Назад").performClick()
        click("История")
        compose.onNodeWithText("Остановлен").assertIsDisplayed()

        click("Датчики")
        compose.onNodeWithText("Показания пока отсутствуют.").assertIsDisplayed()
        click("Настройки")
        compose.onNodeWithText("Алёна Ёлкина").performScrollTo().assertIsDisplayed()
        click("Выйти из аккаунта")
        click("Войти")
        enter("Электронная почта", email)
        enter("Пароль", password)
        click("Войти")
        waitFor("Мои растения")
        click("Мята")
        compose.onNodeWithText("Мята перечная · Канал № 1").assertIsDisplayed()
        compose.onNodeWithText("09:00 · Пн").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun previewRecoveryAndOpenGuestDashboard() {
        click("Войти")
        click("Забыли пароль?")
        enter("Электронная почта", "guest@example.com")
        click("Предпросмотр письма")
        compose.onNodeWithText("Проверьте почту").assertIsDisplayed()
        click("Вернуться ко входу")
        click("Войти в деморежим")
        waitFor("Мои растения")
        click("Датчики")
        compose.onNodeWithText("Влажность почвы").assertIsDisplayed()
        compose.onNodeWithText("46%").performScrollTo().assertIsDisplayed()
        click("Фикус")
        compose.onNodeWithText("34%").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun removeLegacyPlantAndClearOnlyPastWaterings() {
        openSavedGarden()
        click("Мята")
        click("Удалить растение")
        click("Отмена")
        compose.onNodeWithText("Мята").performScrollTo().assertIsDisplayed()
        click("Удалить растение")
        click("Удалить")
        waitFor("Мои растения")
        compose.onNodeWithText("Мята").assertDoesNotExist()

        click("Добавить растение")
        enter("Название", "Базилик")
        click("Сохранить растение")
        compose.onNodeWithText("Канал № 1").assertIsDisplayed()
        compose.onNodeWithContentDescription("Назад").performClick()
        click("История")
        compose.onNodeWithText("Мята").assertIsDisplayed()
        click("Базилик")
        compose.onNodeWithText("У этого растения пока нет поливов.").assertIsDisplayed()

        click("Растения")
        click("Базилик")
        click("Запустить полив")
        click("Запустить")
        compose.onNodeWithText("Удалить растение").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Назад").performClick()
        click("История")
        click("Очистить историю")
        click("Очистить")
        compose.onNodeWithText("Мята").assertDoesNotExist()
        click("Остановить полив")
        compose.onNodeWithText("Остановлен").assertIsDisplayed()
        click("Очистить историю")
        click("Очистить")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Здесь появятся записи о поливе.").assertIsDisplayed()
        click("Растения")
        compose.onNodeWithText("Базилик").assertIsDisplayed()
        compose.onNodeWithText("Мята").assertDoesNotExist()
    }

    @Test
    fun switchToEnglishAndBack() {
        click("Попробовать деморежим")
        click("Настройки")
        click("English")
        waitFor("Language")
        click("Sensors")
        compose.onNodeWithText("Soil moisture").assertIsDisplayed()
        click("Settings")
        compose.activityRule.scenario.recreate()
        waitFor("Language")
        click("Sign out")
        click("Sign in")
        compose.onNodeWithText("Email").assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        click("Русский")
        waitFor("Попробовать деморежим")
    }

    private fun openSavedGarden() {
        val email = "legacy-${UUID.randomUUID()}@example.com"
        val start = System.currentTimeMillis() - 60_000
        compose.activityRule.scenario.onActivity {
            it.getSharedPreferences("irrigation_demo", Context.MODE_PRIVATE).edit()
                .putString("session", email)
                .putString("account/$email", """{"name":"Тест"}""")
                .putString(
                    "garden/$email",
                    """
                    {
                      "plants": [{
                        "slot": 1, "name": "Мята", "species": "", "mode": "MANUAL",
                        "threshold": 35, "maxSeconds": 30, "schedules": [], "readings": []
                      }],
                      "events": [{
                        "slot": 1, "start": $start, "end": ${start + 2_000},
                        "stop": null, "reason": "Вручную"
                      }]
                    }
                    """.trimIndent(),
                )
                .apply()
        }
        compose.activityRule.scenario.recreate()
    }

    private fun click(label: String) {
        val button = compose.onNodeWithText(label)
        if (!button.isDisplayed()) button.performScrollTo()
        button.performClick()
    }

    private fun enter(label: String, value: String) {
        compose.onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextInput(value)
    }

    private fun waitFor(label: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
