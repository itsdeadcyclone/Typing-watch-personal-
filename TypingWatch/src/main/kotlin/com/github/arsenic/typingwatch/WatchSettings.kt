package com.github.arsenic.typingwatch

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.TextView
import com.aliucord.Utils
import com.aliucord.api.SettingsAPI
import com.aliucord.views.TextInput
import com.aliucord.widgets.BottomSheet
import com.discord.views.CheckedSetting
import com.lytefast.flexinput.R

class WatchSettings(private val settings: SettingsAPI) : BottomSheet() {
    override fun onViewCreated(view: View, bundle: Bundle?) {
        super.onViewCreated(view, bundle)
        val ctx = requireContext()

        addView(TextView(ctx, null, 0, R.i.UiKit_Settings_Item_Label).apply {
            text = "User IDs to watch (comma separated)"
        })
        addView(TextInput(ctx).apply {
            editText?.setText(settings.getString(TypingWatch.KEY_IDS, ""))
            editText?.addTextChangedListener(saver(TypingWatch.KEY_IDS))
        })

        addView(TextView(ctx, null, 0, R.i.UiKit_Settings_Item_Label).apply {
            text = "Cooldown per person/channel (seconds)"
        })
        addView(TextInput(ctx).apply {
            editText?.setText(settings.getString(TypingWatch.KEY_COOLDOWN, "60"))
            editText?.addTextChangedListener(saver(TypingWatch.KEY_COOLDOWN))
        })

        addView(Utils.createCheckedSetting(
            ctx, CheckedSetting.ViewType.SWITCH,
            "Skip if I'm viewing that channel", "Only applies while Discord is open"
        ).apply {
            isChecked = settings.getBool(TypingWatch.KEY_SKIP_VIEWING, true)
            setOnCheckedListener { settings.setBool(TypingWatch.KEY_SKIP_VIEWING, it) }
        })
    }

    private fun saver(key: String) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: Editable?) { settings.setString(key, s?.toString() ?: "") }
    }
}
