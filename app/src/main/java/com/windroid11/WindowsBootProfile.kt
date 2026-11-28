package com.windroid11

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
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


    /**
     * Copies a SAF-selected ISO into app-private storage because the QEMU
     * native backend consumes filesystem paths, not content:// URIs.
     */
    fun stageIso(context: Context, uri: Uri): File {
        var displayName = "windows11-install.iso"
        var expectedSize = -1L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) expectedSize = cursor.getLong(sizeIndex)
            }
        }
        require(displayName.endsWith(".iso", ignoreCase = true)) { "Choose a Windows .iso file." }
        val destinationDir = File(context.filesDir, "images").apply { mkdirs() }
        val destination = File(destinationDir, "windows11-install.iso")
        if (destination.isFile && expectedSize > 0L && destination.length() == expectedSize) return destination

        val needed = if (expectedSize > 0L) expectedSize else 512L * 1024L * 1024L
        val available = StatFs(destinationDir.absolutePath).availableBytes
        require(available > needed + 256L * 1024L * 1024L) {
            "Not enough free storage to copy this ISO safely."
        }

        val temporary = File(destinationDir, "windows11-install.iso.partial")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temporary).use { output -> input.copyTo(output, 1024 * 1024) }
            } ?: throw IllegalStateException("Android could not open the selected ISO.")
            require(temporary.length() > 0L) { "The selected ISO is empty." }
            if (expectedSize > 0L) require(temporary.length() == expectedSize) { "ISO copy was incomplete." }
            if (destination.exists()) destination.delete()
            check(temporary.renameTo(destination)) { "Could not finalize the ISO copy." }
        } catch (error: Exception) {
            temporary.delete()
            throw error
        }
        return destination
    }

    fun ensureVirtualDisk(context: Context, capacityGb: Int = 16): File {
        require(capacityGb in 8..32) { "Virtual disk capacity must be 8–32 GB." }
        val directory = File(context.filesDir, "virtual-machine").apply { mkdirs() }
        val disk = File(directory, "windows11-data.img")
        val targetLength = capacityGb.toLong() * 1024L * 1024L * 1024L
        if (disk.exists()) {
            require(disk.isFile && disk.length() == targetLength) {
                "Existing virtual disk has a different size; it was left unchanged."
            }
            return disk
        }
        require(StatFs(directory.absolutePath).availableBytes > 256L * 1024L * 1024L) {
            "Not enough free storage to create the virtual disk."
        }
        val temporary = File(directory, "windows11-data.img.partial")
        try {
            java.io.RandomAccessFile(temporary, "rw").use { file ->
                file.setLength(targetLength)
                file.fd.sync()
            }
            require(temporary.length() == targetLength) { "Virtual disk creation was incomplete." }
            check(temporary.renameTo(disk)) { "Could not finalize the virtual disk." }
        } catch (error: Exception) {
            temporary.delete()
            throw error
        }
        return disk
    }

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
            args.addAll(listOf("-drive", "file=${disk.absolutePath},if=virtio,format=raw"))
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
