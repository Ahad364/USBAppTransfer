package com.usbapptransfer.ui.about;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.usbapptransfer.BuildConfig;
import com.usbapptransfer.databinding.ActivityAboutBinding;
import com.usbapptransfer.ui.onboarding.OnboardingActivity;

public class AboutActivity extends AppCompatActivity {

    private ActivityAboutBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityAboutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootAbout, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        binding.btnBackAbout.setOnClickListener(v -> finish());
        binding.tvAboutVersion.setText("v" + BuildConfig.VERSION_NAME + " (Code " + BuildConfig.VERSION_CODE + ")");
        binding.tvAboutPackage.setText(BuildConfig.APPLICATION_ID);
        binding.btnReplayOnboarding.setOnClickListener(v -> {
            Intent i = new Intent(this, OnboardingActivity.class);
            i.putExtra(OnboardingActivity.EXTRA_REPLAY_MODE, true);
            startActivity(i);
        });
    }
}
