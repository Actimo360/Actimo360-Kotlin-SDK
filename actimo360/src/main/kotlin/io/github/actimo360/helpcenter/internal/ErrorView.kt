package io.github.actimo360.helpcenter.internal

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes

@SuppressLint("ViewConstructor")
internal class ErrorView(
    context: Context,
    @StringRes message: Int,
    @StringRes action: Int,
    onAction: () -> Unit,
) : LinearLayout(context) {

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        val padding = (PADDING_DP * resources.displayMetrics.density).toInt()
        setPadding(padding, padding, padding, padding)

        val messageView = TextView(context).apply {
            setText(message)
            gravity = Gravity.CENTER
        }
        val actionButton = Button(context).apply {
            setText(action)
            setOnClickListener { onAction() }
        }
        addView(messageView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        addView(actionButton, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    private companion object {
        const val PADDING_DP = 24
    }
}
