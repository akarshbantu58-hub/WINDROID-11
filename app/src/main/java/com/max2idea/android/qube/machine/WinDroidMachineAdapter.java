package com.max2idea.android.qube.machine;

import com.max2idea.android.qube.main.Config;

/** Configures the WinDroid x86_64 guest for Q35 + SATA/AHCI storage on ARM64 TCG. */
public final class WinDroidMachineAdapter {
    private WinDroidMachineAdapter() {}

    public static void configure(String isoPath, String diskPath, String uefiCode,
                                 String uefiVars, int memoryMb) {
        Machine machine = new Machine("WinDroid-Windows11", true);
        machine.setArch("x86_64");
        // Q35 provides a modern PCIe platform and a SATA controller suitable for
        // UEFI optical-media boot. The previous "pc" (i440FX/PIIX) profile used
        // IDE paths that were not appearing as a bootable DVD in this firmware.
        machine.setMachineType("q35");
        machine.setCpu("qemu64");
        machine.setCpuNum(1);
        machine.setMemory(memoryMb);
        machine.setEnableKVM(0);
        machine.setEnableMTTCG(1);
        machine.setVga("std");
        machine.setKeyboard("en-us");
        machine.setMouse("usb-tablet");
        machine.setNetwork("User");
        machine.setNetworkCard("e1000");

        // Attach the writable guest disk and Windows ISO to the Q35 AHCI controller.
        machine.setHdaImagePath(diskPath);
        machine.setHdaInterface("ahci");
        machine.setCdImagePath(isoPath);
        machine.setCdInterface("ahci");
        machine.setEnableCDROM(true);

        machine.setBootDevice("d");
        machine.setBootMenu(1);
        machine.setBiosType("UEFI");
        machine.setBiosCode(uefiCode);
        machine.setBiosVars(uefiVars);

        MachineController.getInstance().setMachine(machine);
        Config.enableKVM = false;
        Config.enableMTTCG = true;
    }
}
