package pl.iskri.pocketlock

import android.widget.Button

enum class ButtonLook(private val background: Int, private val textColor: Int) {
    PRIMARY(R.drawable.bg_button_primary, R.color.button_text_primary),
    TONAL(R.drawable.bg_button_tonal, R.color.button_text_tonal),
    WARNING(R.drawable.bg_button_warning, R.color.on_warning);

    fun applyTo(button: Button) {
        button.setBackgroundResource(background)
        button.setTextColor(button.context.getColorStateList(textColor))
    }
}
