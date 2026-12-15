package com.rafiq.app.ui

import android.content.Context
import android.text.InputType
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

object Dialogs {

    /**
     * One-line or multi-line text prompt.
     *
     * The field goes inside a padded FrameLayout and is added to the TextInputLayout with
     * LinearLayout params, because TextInputLayout is a LinearLayout and would throw a
     * ClassCastException if it were handed FrameLayout params.
     */
    fun text(
        context: Context,
        title: String,
        label: String,
        initial: String = "",
        multiline: Boolean = false,
        positive: String = "حفظ",
        onOk: (String) -> Unit
    ) {
        val container = FrameLayout(context)
        val density = context.resources.displayMetrics.density
        val pad = (24 * density).toInt()
        container.setPadding(pad, (8 * density).toInt(), pad, 0)

        val layout = TextInputLayout(context).apply { hint = label }
        val field = TextInputEditText(context).apply {
            setText(initial)
            if (initial.isNotEmpty()) setSelection(initial.length)
            inputType = if (multiline) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            } else {
                InputType.TYPE_CLASS_TEXT
            }
            if (multiline) {
                minLines = 4
                gravity = android.view.Gravity.TOP or android.view.Gravity.START
            }
        }
        layout.addView(
            field,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        container.addView(
            layout,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(container)
            .setNegativeButton("إلغاء", null)
            .setPositiveButton(positive, null)
            .create()

        // The positive button is wired after show() so an empty field keeps the dialog open
        // and says why, instead of closing and looking like nothing happened.
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = field.text?.toString()?.trim().orEmpty()
                if (value.isEmpty()) {
                    layout.error = "محتاج تكتب حاجة هنا"
                } else {
                    layout.error = null
                    dialog.dismiss()
                    onOk(value)
                }
            }
        }
        dialog.show()
    }

    fun confirm(
        context: Context,
        title: String,
        message: String,
        positive: String = "تأكيد",
        onOk: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton("إلغاء", null)
            .setPositiveButton(positive) { _, _ -> onOk() }
            .show()
    }

    fun choose(
        context: Context,
        title: String,
        options: List<String>,
        onPick: (Int) -> Unit
    ) {
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setItems(options.toTypedArray()) { _, which -> onPick(which) }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
