package com.usbapptransfer.ui.onboarding;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.usbapptransfer.R;
import com.usbapptransfer.core.prefs.ThemePrefs;
import com.usbapptransfer.databinding.ActivityOnboardingBinding;
import com.usbapptransfer.ui.main.MainActivity;

public class OnboardingActivity extends AppCompatActivity {

    public static final String EXTRA_REPLAY_MODE = "extra_replay_mode";

    private ActivityOnboardingBinding binding;
    private int stepIndex = 0;
    private boolean replayMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootOnboarding, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        replayMode = getIntent() != null && getIntent().getBooleanExtra(EXTRA_REPLAY_MODE, false);

        binding.btnSkipOnboarding.setOnClickListener(v -> finishOnboarding());
        binding.btnPrevStep.setOnClickListener(v -> {
            if (stepIndex > 0) {
                stepIndex--;
                renderStep();
            }
        });
        binding.btnNextStep.setOnClickListener(v -> {
            if (stepIndex < 2) {
                stepIndex++;
                renderStep();
            } else {
                finishOnboarding();
            }
        });

        renderStep();
    }

    private void renderStep() {
        binding.tvStepBadge.setText(getString(R.string.onboard_step_format, stepIndex + 1, 3));
        if (stepIndex == 0) {
            binding.tvOnboardTitle.setText(R.string.onboard_step1_title);
            binding.tvOnboardBody.setText(R.string.onboard_step1_body);
        } else if (stepIndex == 1) {
            binding.tvOnboardTitle.setText(R.string.onboard_step2_title);
            binding.tvOnboardBody.setText(R.string.onboard_step2_body);
        } else {
            binding.tvOnboardTitle.setText(R.string.onboard_step3_title);
            binding.tvOnboardBody.setText(R.string.onboard_step3_body);
        }
        binding.btnPrevStep.setVisibility(stepIndex == 0 ? View.INVISIBLE : View.VISIBLE);
        binding.btnNextStep.setText(stepIndex == 2 ? R.string.onboard_get_started : R.string.onboard_next);
    }

    private void finishOnboarding() {
        ThemePrefs.setOnboardingCompleted(this, true);
        if (!replayMode) {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }
}
