package com.FreeRave.shredzilla.localization

import android.content.Context
import androidx.annotation.StringRes
import androidx.annotation.PluralsRes
import androidx.core.content.ContextCompat
import java.util.Locale

/** Uses the app's selected language for labels emitted outside composition, including workers. */
object AppText {
    private var applicationContext: Context? = null

    fun initialize(context: Context) {
        applicationContext = context.applicationContext
    }

    private fun context(): Context = ContextCompat.getContextForLanguage(
        checkNotNull(applicationContext) { "AppText must be initialized by the application" }
    )

    fun text(@StringRes resource: Int, vararg arguments: Any?): String {
        val context = context()
        return if (arguments.isEmpty()) context.getString(resource)
        else context.getString(resource, *arguments)
    }

    fun quantity(@PluralsRes resource: Int, count: Int): String =
        context().resources.getQuantityString(resource, count, count)

    // Pure domain models also run in local unit tests, before an Android application exists.
    internal fun catalog(@StringRes resource: Int, canonical: String): String =
        if (applicationContext == null) canonical else text(resource)

    val locale: Locale
        get() = if (applicationContext == null) Locale.getDefault()
        else context().resources.configuration.locales[0]
}
