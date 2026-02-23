package io.legado.app.ui.config

import android.os.Bundle
import android.view.View
import androidx.preference.CheckBoxPreference
import androidx.preference.Preference
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.prefs.fragment.PreferenceFragment
import io.legado.app.lib.theme.primaryColor
import io.legado.app.utils.postEvent
import io.legado.app.utils.putPrefString
import io.legado.app.utils.setEdgeEffectColor
import splitties.init.appCtx

class ThemeConfigFragment : PreferenceFragment() {

    private val themeFollowSystem: CheckBoxPreference? get() = findPreference("theme_follow_system")
    private val themeDay: CheckBoxPreference? get() = findPreference("theme_day")
    private val themeNight: CheckBoxPreference? get() = findPreference("theme_night")
    private val themeEink: CheckBoxPreference? get() = findPreference("theme_eink")

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.pref_config_theme)
        updateCheckState()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.setTitle(R.string.theme_setting)
        listView.setEdgeEffectColor(primaryColor)
    }

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        val currentMode = getCurrentThemeMode()
        val newMode = when (preference.key) {
            "theme_follow_system" -> "0"
            "theme_day" -> "1"
            "theme_night" -> "2"
            "theme_eink" -> "3"
            else -> return super.onPreferenceTreeClick(preference)
        }
        
        // 如果选择的是当前模式，不做任何操作
        if (newMode == currentMode) {
            updateCheckState()
            return true
        }
        
        setThemeMode(newMode)
        return true
    }

    private fun getCurrentThemeMode(): String {
        return appCtx.getSharedPreferences("config", 0)
            .getString(PreferKey.themeMode, "0") ?: "0"
    }

    private fun setThemeMode(mode: String) {
        appCtx.putPrefString(PreferKey.themeMode, mode)
        ThemeConfig.applyDayNight(requireContext())
        postEvent(EventBus.RECREATE, "")
    }

    private fun updateCheckState() {
        val currentMode = getCurrentThemeMode()
        
        themeFollowSystem?.isChecked = currentMode == "0"
        themeDay?.isChecked = currentMode == "1"
        themeNight?.isChecked = currentMode == "2"
        themeEink?.isChecked = currentMode == "3"
    }

}
