package com.guibilar.financeinsights.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.ColorRes
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.guibilar.financeinsights.MainActivity
import com.guibilar.financeinsights.QuickAction
import com.guibilar.financeinsights.R

/** The colour of the icon on the home screen. Each one is an `activity-alias` in the manifest, by [alias]. */
enum class AppIcon(val label: String, @param:ColorRes val color: Int) {
    Terracotta("Terracotta", R.color.icon_terracotta),
    Sage("Sage", R.color.icon_sage),
    Honey("Honey", R.color.icon_honey),
    Dark("Dark", R.color.icon_dark),
    ;

    private val alias get() = "com.guibilar.financeinsights.icon.$name"

    private fun component(context: Context) = ComponentName(context.packageName, alias)

    private fun isEnabled(context: Context): Boolean =
        when (context.packageManager.getComponentEnabledSetting(component(context))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            // As the manifest has it.
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> this == Terracotta
            else -> false
        }

    companion object {
        private const val ADD_TRANSACTION = "add_transaction"

        /** The icon that shows now. Android keeps the choice, so the app has no copy of it. */
        fun current(context: Context): AppIcon = entries.lastOrNull { it.isEnabled(context) } ?: Terracotta

        /** Shows [icon] on the home screen, and only that one. */
        fun set(context: Context, icon: AppIcon) {
            fun enable(one: AppIcon, on: Boolean) = context.packageManager.setComponentEnabledSetting(
                one.component(context),
                if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
            // The new one first: the app is never without an icon.
            enable(icon, true)
            entries.filter { it != icon && it.isEnabled(context) }.forEach { enable(it, false) }
            publishShortcut(context)
        }

        /**
         * At the start of the app: one icon only (a change can have been cut short), and the "Add transaction" shortcut
         * on it. The shortcut is set only when it is not there: the app also starts in the background, where a change on
         * every start runs into Android's rate limit.
         */
        fun keep(context: Context) {
            val icon = current(context)
            if (entries.count { it.isEnabled(context) } != 1) return set(context, icon)
            val shortcut = ShortcutManagerCompat.getDynamicShortcuts(context).firstOrNull { it.id == ADD_TRANSACTION }
            if (shortcut?.activity != icon.component(context)) publishShortcut(context)
        }

        /** Long-pressing the app's icon offers "Add transaction". Android ties a shortcut to the icon that it is on. */
        private fun publishShortcut(context: Context) {
            ShortcutManagerCompat.setDynamicShortcuts(
                context,
                listOf(
                    ShortcutInfoCompat.Builder(context, ADD_TRANSACTION)
                        .setShortLabel("Add transaction")
                        .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_add))
                        .setIntent(Intent(context, MainActivity::class.java).setAction(QuickAction.AddTransaction.intentAction))
                        .setActivity(current(context).component(context))
                        .build(),
                ),
            )
        }
    }
}
