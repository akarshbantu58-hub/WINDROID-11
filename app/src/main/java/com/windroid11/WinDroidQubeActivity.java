package com.windroid11;

import android.content.Intent;
import android.os.Bundle;

import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeActivity;
import com.max2idea.android.qube.main.QubeApplication;
import com.max2idea.android.qube.main.QubeQGEActivity;
import com.max2idea.android.qube.machine.WinDroidMachineAdapter;

/** Loads QubeVM's JNI runtime, configures the x86_64 guest for ARM64 TCG, then opens its display. */
public final class WinDroidQubeActivity extends QubeActivity {
    public static final String EXTRA_ISO = "windroid.iso";
    public static final String EXTRA_DISK = "windroid.disk";
    public static final String EXTRA_UEFI_CODE = "windroid.uefi.code";
    public static final String EXTRA_UEFI_VARS = "windroid.uefi.vars";
    public static final String EXTRA_MEMORY_MB = "windroid.memory.mb";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        QubeApplication.arch = Config.Arch.x86_64;
        Config.clientClass = getClass();
        Config.enableKVM = false;
        Config.enableMTTCG = true;
        super.onCreate(savedInstanceState);

        Intent source = getIntent();
        String iso = source.getStringExtra(EXTRA_ISO);
        String disk = source.getStringExtra(EXTRA_DISK);
        String code = source.getStringExtra(EXTRA_UEFI_CODE);
        String vars = source.getStringExtra(EXTRA_UEFI_VARS);
        int memory = source.getIntExtra(EXTRA_MEMORY_MB, 1536);
        if (iso == null || disk == null || code == null || vars == null) {
            finish();
            return;
        }
        WinDroidMachineAdapter.configure(iso, disk, code, vars, memory);
        startActivity(new Intent(this, QubeQGEActivity.class));
        finish();
    }

    @Override
    protected void loadQEMULib() {
        System.loadLibrary("qemu-system-x86_64");
    }
}
