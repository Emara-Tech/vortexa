package com.nazzilha.app.ui

import android.content.Context
import androidx.annotation.StringRes

/** نص بيتترجم وقت العرض بلغة التطبيق الحالية، مش وقت ما الرسالة اتعملت */
sealed class UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText()
    data class Raw(val text: String) : UiText()

    fun resolve(context: Context): String = when (this) {
        is Raw -> text
        is Res -> {
            val resolvedArgs = args.map { if (it is UiText) it.resolve(context) else it }
            if (resolvedArgs.isEmpty()) context.getString(id)
            else context.getString(id, *resolvedArgs.toTypedArray())
        }
    }
}
