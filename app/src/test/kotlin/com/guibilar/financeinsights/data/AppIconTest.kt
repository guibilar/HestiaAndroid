package com.guibilar.financeinsights.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.guibilar.financeinsights.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The icon on the home screen: always one, in the picked colour, and what opens the app by name still does. */
@RunWith(RobolectricTestRunner::class)
class AppIconTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** What the home screen shows for the app. */
    private fun launcherIcons(): List<String> =
        context.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
            0,
        ).map { it.activityInfo.name.substringAfterLast('.') }

    private fun assertOnly(icon: AppIcon) {
        assertEquals(listOf(icon.name), launcherIcons())
        assertEquals(icon, AppIcon.current(context))
        val shortcut = ShortcutManagerCompat.getDynamicShortcuts(context).single()
        assertEquals("com.guibilar.financeinsights.icon.${icon.name}", shortcut.activity?.className)
        assertEquals(MainActivity::class.java.name, shortcut.intent.component?.className)
        // The widget and the notifications open it by name.
        assertNotNull(context.packageManager.resolveActivity(Intent(context, MainActivity::class.java), 0))
    }

    @Test
    fun `the app starts with the terracotta icon`() = assertOnly(AppIcon.Terracotta)

    @Test
    fun `each pick leaves one icon, with the shortcut on it`() {
        (AppIcon.entries + AppIcon.entries.reversed()).forEach { icon ->
            AppIcon.set(context, icon)
            assertOnly(icon)
        }
    }

    @Test
    fun `a change that was cut short ends at the next start`() {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context.packageName, "com.guibilar.financeinsights.icon.Honey"),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        assertEquals(2, launcherIcons().size)
        AppIcon.keep(context)
        assertOnly(AppIcon.Honey)
    }
}
