package com.palm.aura.utils

import android.content.Context
import android.content.res.AssetManager
import android.util.Log
import java.io.*

object FileCopyUtils {
    private const val TAG = "FileCopyUtils"
    private const val BUFFER_SIZE = 8192

    /**
     * Copy assets from asset folder to the target directory
     * @param context the application context
     * @param assetRoot the root folder in assets to copy from
     * @param targetDir the target directory on the device
     */
    fun copyAssets(context: Context, assetRoot: String, targetDir: File) {
        val assetManager: AssetManager = context.assets
        Log.d(TAG, "Starting asset copy from '$assetRoot' to '${targetDir.absolutePath}'")

        // Early return if targetDir creation fails
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            Log.e(TAG, "Failed to create directory: ${targetDir.absolutePath}")
            return
        }

        try {
            copyAssetRecursively(assetManager, assetRoot, targetDir)
            Log.d(TAG, "Finished copying assets from '$assetRoot'")
        } catch (e: IOException) {
            Log.e(TAG, "Failed to copy assets from: $assetRoot", e)
        }
    }

    /**
     * Recursively copy assets from a directory in assets
     * @param assetManager the AssetManager instance
     * @param assetPath the path in the assets directory
     * @param targetDir the target directory on the device
     */
    @Throws(IOException::class)
    private fun copyAssetRecursively(assetManager: AssetManager, assetPath: String, targetDir: File) {
        val assets = assetManager.list(assetPath)

        // Early return if assetManager returns null
        if (assets == null) {
            Log.w(TAG, "AssetManager returned null for path: $assetPath")
            return
        }

        if (assets.isEmpty()) {
            // It's a file, copy it
            val destFile = File(targetDir, File(assetPath).name)
            copyAssetFile(assetManager, assetPath, destFile)
            return
        }

        // It's a directory, create it and copy its contents
        val subDir = if (assetPath.isEmpty()) targetDir else File(targetDir, assetPath)

        // Early return if directory creation fails
        if (!subDir.exists() && !subDir.mkdirs()) {
            Log.e(TAG, "Failed to create directory: ${subDir.absolutePath}")
            return
        }

        for (asset in assets) {
            val subAssetPath = if (assetPath.isEmpty()) asset else "$assetPath/$asset"
            copyAssetRecursively(assetManager, subAssetPath, subDir)
        }
    }

    /**
     * Copy a single file from assets to the target location
     * @param assetManager the AssetManager instance
     * @param assetPath the path of the asset file
     * @param destFile the destination file on the device
     */
    private fun copyAssetFile(assetManager: AssetManager, assetPath: String, destFile: File) {
        // Early return if the file already exists
        if (destFile.exists()) {
            Log.i(TAG, "File already exists, skipping copy: ${destFile.absolutePath}")
            return
        }

        val parentDir = destFile.parentFile
        // Early return if parent directory creation fails
        if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs()) {
            Log.e(TAG, "Failed to create parent directory: ${parentDir.absolutePath}")
            return
        }

        try {
            assetManager.open(assetPath).use { inputStream ->
                FileOutputStream(destFile).use { outputStream ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var bytesRead: Int
                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        outputStream.write(buffer, 0, bytesRead)
                    }
                    Log.i(TAG, "Copied asset file: $assetPath -> ${destFile.absolutePath}")
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to copy file: $assetPath", e)
        }
    }
}
