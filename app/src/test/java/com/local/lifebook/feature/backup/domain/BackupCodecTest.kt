package com.local.lifebook.feature.backup.domain

import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.LedgerEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.AccountType
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.DarkModePreference
import com.local.lifebook.core.settings.LaunchTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** 备份 JSON：编解码往返、格式校验与摘要统计。 */
class BackupCodecTest {

    private val settings = AppSettings(
        themePreset = 3,
        darkMode = DarkModePreference.DARK,
        notificationsEnabled = false,
        focusDurationMinutes = 45,
    )

    private fun payload() = BackupPayload(
        exportedAt = 1_750_000_000_000L,
        ledgers = listOf(LedgerEntity(id = 1L, name = "日常", isDefault = true)),
        accounts = listOf(AccountEntity(id = 1L, name = "现金", type = AccountType.CASH)),
        categories = listOf(CategoryEntity(id = 1L, name = "餐饮", kind = TransactionKind.EXPENSE)),
        transactions = listOf(
            TransactionEntity(
                id = 1L,
                ledgerId = 1L,
                accountId = 1L,
                categoryId = 1L,
                kind = TransactionKind.EXPENSE,
                amount = 1200L,
                occurredAt = 1_750_000_000_000L,
                note = "午饭",
            ),
        ),
        habits = listOf(HabitEntity(id = 1L, name = "喝水", targetCount = 8, startDate = 20_000L)),
        todos = listOf(TodoEntity(id = 1L, listId = 1L, title = "买菜")),
        diaries = listOf(
            DiaryEntity(
                id = 1L,
                date = 20_600L,
                title = "今天",
                content = "天气很好",
                imagePaths = listOf("/data/user/0/com.local.lifebook/files/diary_images/a.jpg"),
            ),
        ),
        settings = settings,
        assets = listOf(
            BackupAsset(
                path = "/data/user/0/com.local.lifebook/files/diary_images/a.jpg",
                base64 = "aGVsbG8=",
            ),
        ),
    )

    @Test
    fun roundTripKeepsAllFields() {
        val decoded = BackupCodec.decode(BackupCodec.encode(payload()))

        assertEquals(1, decoded.ledgers.size)
        assertEquals("日常", decoded.ledgers.single().name)
        assertEquals(1200L, decoded.transactions.single().amount)
        assertEquals("午饭", decoded.transactions.single().note)
        assertEquals(settings, decoded.settings)
        assertEquals(1, decoded.assets.size)
        assertEquals("aGVsbG8=", decoded.assets.single().base64)
    }

    @Test
    fun summaryCountsRecordsImagesAndSettings() {
        val summary = BackupCodec.summary(payload())

        assertEquals(7, summary.recordCount)
        assertEquals(1, summary.imageCount)
        assertTrue(summary.hasSettings)
        assertTrue(summary.description().contains("7 条记录"))
    }

    @Test
    fun rejectsForeignOrIncompleteFiles() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode("{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode(
                """{"format":"other-app","version":1,"exportedAt":1}""",
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode(
                """{"format":"lifebook-backup","version":99,"exportedAt":1}""",
            )
        }
    }

    @Test
    fun oldBackupWithoutLaunchTabDefaultsToToday() {
        val json = BackupCodec.encode(payload())
            .replace(Regex(",\\s*\"launchTab\"\\s*:\\s*\"[A-Z_]+\""), "")
        val decoded = BackupCodec.decode(json)
        assertEquals(LaunchTab.TODAY, decoded.settings?.launchTab)
    }

    @Test
    fun launchTabRoundTrips() {
        val custom = payload().copy(settings = settings.copy(launchTab = LaunchTab.LEDGER))
        val decoded = BackupCodec.decode(BackupCodec.encode(custom))
        assertEquals(LaunchTab.LEDGER, decoded.settings?.launchTab)
    }

    @Test
    fun oldBackupWithoutNotificationPromptShownDefaultsToFalse() {
        val json = BackupCodec.encode(payload())
            .replace(Regex(",\\s*\"notificationPromptShown\"\\s*:\\s*(true|false)"), "")
        val decoded = BackupCodec.decode(json)
        assertFalse(decoded.settings?.notificationPromptShown ?: true)
    }

    @Test
    fun notificationPromptShownRoundTrips() {
        val custom = payload().copy(settings = settings.copy(notificationPromptShown = true))
        val decoded = BackupCodec.decode(BackupCodec.encode(custom))
        assertTrue(decoded.settings?.notificationPromptShown == true)
    }

    @Test
    fun acceptsOlderBackupVersionsForThemeReset() {
        val old = BackupCodec.encode(payload()).replace("\"version\": 3", "\"version\": 2")
        assertEquals(2, BackupCodec.decode(old).version)
    }

    @Test
    fun fileNameUsesJsonExtension() {
        val name = BackupCodec.fileName(0L)
        assertTrue(name.startsWith("lifebook-backup-"))
        assertTrue(name.endsWith(".json"))
    }
}
