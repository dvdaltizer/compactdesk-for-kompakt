package app.kompakt.desk.model

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * Words for code that draws without Compose (the desk's screens, the data they're made from): the app's own strings in
 * the phone's language. Set once when the app starts ([DeskApp]), and by the render tests.
 */
object Words {
    @Volatile lateinit var app: Context

    fun s(@StringRes id: Int, vararg args: Any): String = app.getString(id, *args)

    fun p(@PluralsRes id: Int, n: Int, vararg args: Any): String = app.resources.getQuantityString(id, n, *args)

    /** The phone's language, "en", "pl", "de"… */
    val language: String get() = app.resources.configuration.locales[0].language
}
