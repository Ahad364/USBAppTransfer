package com.usbapptransfer.ui.splash;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.DecelerateInterpolator;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.usbapptransfer.core.prefs.ThemePrefs;
import com.usbapptransfer.databinding.ActivitySplashBinding;
import com.usbapptransfer.ui.main.MainActivity;
import com.usbapptransfer.ui.onboarding.OnboardingActivity;

@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DELAY_MS = 1200L;

    private ActivitySplashBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable launchNextRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isFinishing() && !isDestroyed()) {
                Class<?> nextScreen = ThemePrefs.isOnboardingCompleted(SplashActivity.this)
                        ? MainActivity.class
                        : OnboardingActivity.class;
                startActivity(new Intent(SplashActivity.this, nextScreen));
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                finish();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        animateIntro();
        handler.postDelayed(launchNextRunnable, SPLASH_DELAY_MS);
    }

    private void animateIntro() {
        binding.logoContainer.setAlpha(0f);
        binding.logoContainer.setScaleX(0.85f);
        binding.logoContainer.setScaleY(0.85f);
        binding.titleGroup.setAlpha(0f);
        binding.titleGroup.setTranslationY(24f);
        binding.offlineBadge.setAlpha(0f);

        binding.logoContainer.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(500L).setInterpolator(new DecelerateInterpolator()).start();
        binding.titleGroup.animate().alpha(1f).translationY(0f).setStartDelay(160L)
                .setDuration(450L).setInterpolator(new DecelerateInterpolator()).start();
        binding.offlineBadge.animate().alpha(1f).setStartDelay(280L).setDuration(400L).start();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(launchNextRunnable);
        super.onDestroy();
    }
}
