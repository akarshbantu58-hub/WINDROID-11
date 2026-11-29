package com.windroid11;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import java.io.File;

import com.max2idea.android.qube.files.FileInstaller;
import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeActivity;
import com.max2idea.android.qube.main.QubeApplication;
import com.max2idea.android.qube.machine.WinDroidMachineAdapter;

/** Loads QubeVM's JNI runtime, configures the x86_64 guest for ARM64 TCG, then opens its display. */
public final class WinDroidQubeActivity extends QubeActivity {
    private static final String TAG = "WinDroidQube";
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
        // QubeActivity loads JNI libraries during onCreate only when this flag is true.
        Config.loadNativeLibsEarly = true;
        Config.loadNativeLibsMainThread = true;
        try {
            super.onCreate(savedInstanceState);
        } catch (RuntimeException | LinkageError error) {
            Log.e(TAG, "QubeVM activity initialization failed", error);\n            CrashReporter.INSTANCE.record(this, "QubeVM activity initialization", error);
            Toast.makeText(this, "QubeVM initialization failed: " +
                    (error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage()),
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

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
        try {
            requireReadableFile(iso, "Windows ISO");
            requireReadableFile(disk, "Virtual disk");
            requireReadableFile(code, "UEFI firmware");
            requireReadableFile(vars, "UEFI variables");
            FileInstaller.installFiles(this, false);
            WinDroidMachineAdapter.configure(iso, disk, code, vars, memory);
            // QubeActivity owns the registered QGE launcher and VM service dispatch.
            startVM();
        } catch (Exception | LinkageError error) {
            Log.e(TAG, "Unable to initialize Windows VM", error);\n            CrashReporter.INSTANCE.record(this, "QEMU VM startup", error);
            Toast.makeText(this, "VM startup failed: " +
                    (error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage()),
                    Toast.LENGTH_LONG).show();
        }
    }

    private static void requireReadableFile(String path, String label) {
        File file = new File(path);
        if (!file.isFile() || !file.canRead() || file.length() == 0L) {
            throw new IllegalStateException(label + " is missing or unreadable: " + path);
        }
    }

    @Override
    protected void loadQEMULib() {
        System.loadLibrary("qemu-system-x86_64");
    }
}
