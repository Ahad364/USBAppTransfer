package com.usbapptransfer.ui.settings;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.usbapptransfer.BuildConfig;
import com.usbapptransfer.R;
import com.usbapptransfer.core.device.DeviceCapabilitySummary;
import com.usbapptransfer.core.prefs.ThemePrefs;
import com.usbapptransfer.databinding.FragmentSettingsBinding;
import com.usbapptransfer.ui.about.AboutActivity;
import com.usbapptransfer.ui.onboarding.OnboardingActivity;

public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        int savedTheme = ThemePrefs.getSavedThemeMode(requireContext());
        if (savedTheme == ThemePrefs.THEME_LIGHT) binding.toggleThemeGroup.check(R.id.btn_theme_light);
        else if (savedTheme == ThemePrefs.THEME_SYSTEM) binding.toggleThemeGroup.check(R.id.btn_theme_system);
        else binding.toggleThemeGroup.check(R.id.btn_theme_dark);

        binding.toggleThemeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.btn_theme_light) ThemePrefs.saveThemeMode(requireContext(), ThemePrefs.THEME_LIGHT);
            else if (checkedId == R.id.btn_theme_system) ThemePrefs.saveThemeMode(requireContext(), ThemePrefs.THEME_SYSTEM);
            else if (checkedId == R.id.btn_theme_dark) ThemePrefs.saveThemeMode(requireContext(), ThemePrefs.THEME_DARK);
        });

        String savedLang = ThemePrefs.getSavedLanguage(requireContext());
        if (ThemePrefs.LANG_BN.equals(savedLang)) binding.toggleLanguageGroup.check(R.id.btn_lang_bn);
        else if (ThemePrefs.LANG_SYSTEM.equals(savedLang)) binding.toggleLanguageGroup.check(R.id.btn_lang_system);
        else binding.toggleLanguageGroup.check(R.id.btn_lang_en);

        binding.toggleLanguageGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.btn_lang_bn) ThemePrefs.saveLanguage(requireContext(), ThemePrefs.LANG_BN);
            else if (checkedId == R.id.btn_lang_system) ThemePrefs.saveLanguage(requireContext(), ThemePrefs.LANG_SYSTEM);
            else if (checkedId == R.id.btn_lang_en) ThemePrefs.saveLanguage(requireContext(), ThemePrefs.LANG_EN);
        });

        binding.btnOpenOnboardingFromSettings.setOnClickListener(v -> {
            Intent i = new Intent(requireContext(), OnboardingActivity.class);
            i.putExtra(OnboardingActivity.EXTRA_REPLAY_MODE, true);
            startActivity(i);
        });
        binding.btnOpenAbout.setOnClickListener(v -> startActivity(new Intent(requireContext(), AboutActivity.class)));

        DeviceCapabilitySummary summary = DeviceCapabilitySummary.inspect(requireContext());
        binding.tvAppPackageId.setText(BuildConfig.APPLICATION_ID);
        binding.tvAppVersion.setText(BuildConfig.VERSION_NAME);
        binding.tvManifestAudit.setText(summary.hasZeroNetworkPermissions() ? getString(R.string.offline_audit_pass) : getString(R.string.offline_check_failed));
    }

    @Override public void onDestroyView() { super.onDestroyView(); binding = null; }
}
