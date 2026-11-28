package com.windroid11

import android.content.Context
import java.io.File
import java.io.FileOutputStream

/**
 * Windows 11 x86_64 guest boot profile for an ARM64 Android host.
 *
 * This builds the argument vector and stages writable UEFI variables.
 * It does not launch QEMU; the QubeVM JNI/service/display adapter is a
 * separate integration step.
 */
object WindowsBootProfile {
    data class Plan(
        val arguments: List<String>,
        val firmwareDirectory: File,
        val uefiCode: File,
        val uefiVars: File
    )

    fun prepare(
        context: Context,
        isoPath: String,
        memoryMb: Int = 1536,
        width: Int = 1280,
        height: Int = 800,
        diskPath: String? = null
    ): Plan {
        require(isoPath.isNotBlank()) { "A local Windows ISO path is required." }
        val iso = File(isoPath)
        require(iso.isFile && iso.canRead()) { "Windows ISO is missing or unreadable." }
        require(iso.extension.equals("iso", ignoreCase = true)) { "Selected image must be an ISO file." }
        require(memoryMb in 1024..2048) { "Guest RAM must be between 1 and 2 GB for this tablet profile." }
        require(width in 800..1920 && height in 600..1200) { "Unsupported guest display size." }

        val romDir = File(context.cacheDir, "qube/roms").apply { mkdirs() }
        val code = stageAsset(context, "roms/QUBE_x86_EFI.fd", File(romDir, "QUBE_x86_EFI.fd"))
        val vars = stageWritableAsset(context, "roms/QUBE_x86_VARS.fd", File(context.filesDir, "qube/firmware/QUBE_x86_VARS.fd"))

        val args = mutableListOf(
            "libqemu-system-x86_64.so",
            "-L", romDir.absolutePath,
            "-machine", "q35",
            "-accel", "tcg,thread=multi",
            "-cpu", "qemu64",
            "-smp", "2",
            "-m", "${memoryMb}M",
            "-rtc", "base=localtime",
            "-drive", "if=pflash,unit=0,format=raw,readonly=on,file=${code.absolutePath}",
            "-drive", "if=pflash,unit=1,format=raw,file=${vars.absolutePath}",
            "-drive", "file=${iso.absolutePath},media=cdrom,if=ide,index=2,readonly=on",
            "-boot", "order=d,menu=on",
            "-vga", "std",
            "-display", "qube-qge",
            "-device", "qemu-xhci",
            "-device", "usb-kbd",
            "-device", "usb-tablet",
            "-netdev", "user,id=net0",
            "-device", "e1000,netdev=net0",
            "-no-reboot"
        )

        if (!diskPath.isNullOrBlank()) {
            val disk = File(diskPath)
            require(disk.isFile && disk.canRead()) { "Virtual disk is missing or unreadable." }
            args.addAll(listOf("-drive", "file=${disk.absolutePath},if=virtio,format=qcow2"))
        }

        return Plan(args, romDir, code, vars)
    }

    private fun stageAsset(context: Context, assetName: String, target: File): File {
        target.parentFile?.mkdirs()
        if (!target.isFile || target.length() == 0L) {
            context.assets.open(assetName).use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
        }
        check(target.isFile && target.length() > 0L) { "Required firmware asset is missing: $assetName" }
        return target
    }

    private fun stageWritableAsset(context: Context, assetName: String, target: File): File {
        target.parentFile?.mkdirs()
        if (!target.isFile || target.length() == 0L) {
            context.assets.open(assetName).use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
        }
        check(target.isFile && target.length() > 0L) { "Required writable UEFI variables are missing: $assetName" }
        return target
    }
}
