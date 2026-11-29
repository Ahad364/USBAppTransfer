package com.usbapptransfer.ui.main;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.usbapptransfer.R;
import com.usbapptransfer.databinding.ActivityMainBinding;
import com.usbapptransfer.ui.files.FileBrowserFragment;
import com.usbapptransfer.ui.home.HomeFragment;
import com.usbapptransfer.ui.settings.SettingsFragment;
import com.usbapptransfer.ui.transfer.TransferFragment;
import com.usbapptransfer.ui.usb.UsbDiagnosticsFragment;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_TAB = "extra_open_tab";
    private static final String KEY_SELECTED_TAB = "selected_tab_id";

    private ActivityMainBinding binding;
    private int currentTabId = R.id.nav_home;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootCoordinator, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.fragmentContainer.setPadding(insets.left, insets.top, insets.right, 0);
            binding.bottomNavigation.setPadding(insets.left, 0, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        if (savedInstanceState != null) {
            currentTabId = savedInstanceState.getInt(KEY_SELECTED_TAB, R.id.nav_home);
        } else {
            int requested = getIntent() != null ? getIntent().getIntExtra(EXTRA_OPEN_TAB, R.id.nav_home) : R.id.nav_home;
            currentTabId = requested;
            showFragmentForTab(currentTabId);
        }

        binding.bottomNavigation.setSelectedItemId(currentTabId);
        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == currentTabId && getSupportFragmentManager().findFragmentById(R.id.fragment_container) != null) return true;
            currentTabId = itemId;
            showFragmentForTab(itemId);
            return true;
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.hasExtra(EXTRA_OPEN_TAB)) {
            int requested = intent.getIntExtra(EXTRA_OPEN_TAB, R.id.nav_home);
            binding.bottomNavigation.setSelectedItemId(requested);
        }
    }

    public void navigateToUsbTab() { binding.bottomNavigation.setSelectedItemId(R.id.nav_usb); }
    public void navigateToTransferTab() { binding.bottomNavigation.setSelectedItemId(R.id.nav_transfer); }
    public void navigateToFilesTab() { binding.bottomNavigation.setSelectedItemId(R.id.nav_files); }

    private void showFragmentForTab(int tabId) {
        Fragment target;
        if (tabId == R.id.nav_files) {
            target = new FileBrowserFragment();
        } else if (tabId == R.id.nav_transfer) {
            target = new TransferFragment();
        } else if (tabId == R.id.nav_usb) {
            target = new UsbDiagnosticsFragment();
        } else if (tabId == R.id.nav_settings) {
            target = new SettingsFragment();
        } else {
            target = new HomeFragment();
        }

        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, target)
                .commit();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_TAB, currentTabId);
    }
}
