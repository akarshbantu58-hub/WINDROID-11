package com.max2idea.android.qube.machine;

import com.max2idea.android.qube.main.Config;

/** Configures the QubeVM machine model for WinDroid's x86_64 guest. */
public final class WinDroidMachineAdapter {
    private WinDroidMachineAdapter() {}

    public static void configure(String isoPath, String diskPath, String uefiCode,
                                 String uefiVars, int memoryMb) {
        Machine machine = new Machine("WinDroid-Windows11", true);
        machine.setArch("x86_64");
        machine.setMachineType("pc");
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
        machine.setHdaImagePath(diskPath);
        machine.setHdaInterface("ide");
        machine.setCdImagePath(isoPath);
        machine.setCdInterface("ide");
        machine.setEnableCDROM(true);
        machine.setBootDevice("d");
        machine.setBiosType("UEFI");
        machine.setBiosCode(uefiCode);
        machine.setBiosVars(uefiVars);
        machine.setExtraParams("-boot order=d,menu=on");
        MachineController.getInstance().setMachine(machine);
        Config.enableKVM = false;
        Config.enableMTTCG = true;
    }
}
