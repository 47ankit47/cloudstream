package com.lagradost.cloudstream3.ui.settings

import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.annotation.RequiresApi
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.AllLanguagesName
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.ui.APIRepository
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.getPref
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.setPaddingBottom
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.setToolBarScrollFlags
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.setUpToolbar
import com.lagradost.cloudstream3.utils.AppContextUtils.getApiDubstatusSettings
import com.lagradost.cloudstream3.utils.AppContextUtils.getApiProviderLangSettings
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.DubStatus
import com.lagradost.cloudstream3.utils.SingleSelectionHelper.showMultiDialog
import com.lagradost.cloudstream3.utils.SubtitleHelper
import com.lagradost.cloudstream3.utils.UIHelper.hideKeyboard

class SettingsProviders : PreferenceFragmentCompat() {

    @RequiresApi(Build.VERSION_CODES.M)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setUpToolbar(R.string.nsfw)
        setPaddingBottom()
        setToolBarScrollFlags()
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        hideKeyboard()
        setPreferencesFromResource(R.xml.settings_providers, rootKey)

        val settingsManager = PreferenceManager.getDefaultSharedPreferences(requireContext())

        // NSFW preference logic
        var nsfwEnabled = settingsManager.getBoolean(getString(R.string.enable_nsfw_on_providers_key), false)

        val nsfwPreference = Preference(requireContext()).apply {
            key = "redo_setup_key" // ← Add this line
            title = getString(R.string.redo_setup_process)
            setOnPreferenceClickListener {
                findNavController().navigate(R.id.navigation_setup_media, null)
                true
            }
        }


        // Add or remove NSFW preference based on its state
        if (nsfwEnabled) {
            preferenceScreen.addPreference(nsfwPreference)
        }

        getPref(R.string.enable_nsfw_on_providers_key)?.setOnPreferenceChangeListener { _, newValue ->
            nsfwEnabled = newValue as Boolean
            if (nsfwEnabled) {
                if (preferenceScreen.findPreference<Preference>(nsfwPreference.key) == null) {
                    preferenceScreen.addPreference(nsfwPreference)
                }
            } else {
                if (preferenceScreen.findPreference<Preference>(nsfwPreference.key) != null) {
                    preferenceScreen.removePreference(nsfwPreference)
                }
            }
            true
        }


        // Hide unnecessary preferences
        hidePreference("provider_lang_key")
        hidePreference("prefer_media_type_key")
        hidePreference("display_sub_key")
        hidePreference("test_providers_key")
        hidePreference("prefer_media_type_key_2")

        if (!settingsManager.contains(getString(R.string.enable_nsfw_on_providers_key))) {
            settingsManager.edit().putBoolean(getString(R.string.enable_nsfw_on_providers_key), true).apply()
        }
        // Display subtitle settings
        getPref(R.string.display_sub_key)?.setOnPreferenceClickListener {
            activity?.getApiDubstatusSettings()?.let { current ->
                val dublist = DubStatus.entries
                val names = dublist.map { it.name }

                val currentList = current.map { dublist.indexOf(it) }
                activity?.showMultiDialog(
                    names,
                    currentList,
                    getString(R.string.display_subbed_dubbed_settings),
                    {}
                ) { selectedList ->
                    APIRepository.dubStatusActive = selectedList.map { dublist[it] }.toHashSet()

                    settingsManager.edit().putStringSet(
                        this.getString(R.string.display_sub_key),
                        selectedList.map { names[it] }.toMutableSet()
                    ).apply()
                }
            }
            true
        }

        // Test providers
        getPref(R.string.test_providers_key)?.setOnPreferenceClickListener {
            val options = NavOptions.Builder()
                .setEnterAnim(R.anim.enter_anim)
                .setExitAnim(R.anim.exit_anim)
                .setPopEnterAnim(R.anim.pop_enter)
                .setPopExitAnim(R.anim.pop_exit)
                .build()

            this@SettingsProviders.findNavController()
                .navigate(R.id.navigation_test_providers, null, options)
            true
        }

        // Preferred media type settings
        getPref(R.string.prefer_media_type_key)?.setOnPreferenceClickListener {
            val names = enumValues<TvType>().sorted().map { it.name }
            val default = enumValues<TvType>().sorted().map { it.ordinal }

            val defaultSet = default.map { it.toString() }.toSet()
            val currentList = settingsManager.getStringSet(getString(R.string.prefer_media_type_key), defaultSet)
                ?.map { it.toInt() } ?: default

            activity?.showMultiDialog(
                names,
                currentList,
                getString(R.string.preferred_media_settings),
                {}
            ) { selectedList ->
                settingsManager.edit().putStringSet(
                    this.getString(R.string.prefer_media_type_key),
                    selectedList.map { it.toString() }.toMutableSet()
                ).apply()
                DataStoreHelper.currentHomePage = null
            }
            true
        }

        // Provider language settings
        getPref(R.string.provider_lang_key)?.setOnPreferenceClickListener {
            activity?.getApiProviderLangSettings()?.let { current ->
                val languages = synchronized(APIHolder.apis) {
                    APIHolder.apis.map { it.lang }.toSet()
                        .sortedBy { SubtitleHelper.fromTwoLettersToLanguage(it) } + AllLanguagesName
                }

                val currentList = current.map { languages.indexOf(it) }

                val names = languages.map {
                    if (it == AllLanguagesName) {
                        Pair(it, getString(R.string.all_languages_preference))
                    } else {
                        val emoji = SubtitleHelper.getFlagFromIso(it)
                        val name = SubtitleHelper.fromTwoLettersToLanguage(it)
                        val fullName = "$emoji $name"
                        Pair(it, fullName)
                    }
                }

                activity?.showMultiDialog(
                    names.map { it.second },
                    currentList,
                    getString(R.string.provider_lang_settings),
                    {}
                ) { selectedList ->
                    settingsManager.edit().putStringSet(
                        this.getString(R.string.provider_lang_key),
                        selectedList.map { names[it].first }.toMutableSet()
                    ).apply()
                }
            }
            true
        }
    }

    private fun hidePreference(key: String) {
        findPreference<Preference>(key)?.isVisible = false
    }
}
