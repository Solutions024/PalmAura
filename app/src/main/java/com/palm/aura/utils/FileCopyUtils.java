package com.palm.aura.utils;

import java.io.*;
import android.util.Log;
import android.content.Context;
import android.content.res.AssetManager;

public class FileCopyUtils {
    private static final String TAG = "FileCopyUtils";
    private static final int BUFFER_SIZE = 8192;

    public static void copyAssets(Context context, String assetRoot, File targetDir) {
        AssetManager assetManager = context.getAssets();
        Log.d(TAG, "Starting asset copy from '" + assetRoot + "' to '" + targetDir.getAbsolutePath() + "'");
        try {
            if (!targetDir.exists()) {
                targetDir.mkdirs();
                Log.d(TAG, "Created directory: " + targetDir.getAbsolutePath());
            } else {
                Log.d(TAG, "Directory already exists: " + targetDir.getAbsolutePath());
            }

            copyAssetRecursively(assetManager, assetRoot, targetDir);
            Log.d(TAG, "Finished copying assets from '" + assetRoot + "'");
        } catch (IOException e) {
            Log.e(TAG, "Failed to copy assets from: " + assetRoot, e);
        }
    }

    private static void copyAssetRecursively(AssetManager assetManager, String assetPath,
                                             File targetDir) throws IOException {
        String[] assets = assetManager.list(assetPath);
        if (assets == null) {
            Log.w(TAG, "AssetManager returned null for path: " + assetPath);
            return;
        }

        if (assets.length == 0) {
            // This is a file, copy it
            File destFile = new File(targetDir, new File(assetPath).getName());
            Log.d(TAG, "Copying file asset: '" + assetPath + "' to '" + destFile.getAbsolutePath() + "'");
            copyAssetFile(assetManager, assetPath, destFile);
        } else {
            // This is a directory, create it and copy contents
            File subDir;
            if (assetPath.isEmpty()) {
                subDir = targetDir;
            } else {
                subDir = new File(targetDir, assetPath);
                if (!subDir.exists()) {
                    boolean created = subDir.mkdirs();
                    if (created) {
                        Log.d(TAG, "Created directory: " + subDir.getAbsolutePath());
                    } else {
                        Log.e(TAG, "Failed to create directory: " + subDir.getAbsolutePath());
                        return;
                    }
                } else {
                    Log.d(TAG, "Directory already exists: " + subDir.getAbsolutePath());
                }
            }

            for (String asset : assets) {
                String subAssetPath = assetPath.isEmpty() ? asset : assetPath + "/" + asset;
                // Pass the subdirectory as the target directory for the recursive call
                // This way files will be placed in the correct subdirectory
                File newTargetDir = assetPath.isEmpty() ? targetDir : subDir;
                copyAssetRecursively(assetManager, subAssetPath, newTargetDir);
            }
        }
    }

    private static void copyAssetFile(AssetManager assetManager, String assetPath, File destFile) {
        if (destFile.exists()) {
            Log.i(TAG, "File already exists, skipping copy: " + destFile.getAbsolutePath());
            return;
        }

        File parentDir = destFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            boolean created = parentDir.mkdirs();
            if (created) {
                Log.d(TAG, "Created parent directory: " + parentDir.getAbsolutePath());
            } else {
                Log.e(TAG, "Failed to create parent dir: " + parentDir.getAbsolutePath());
                return;
            }
        }

        try (InputStream in = assetManager.open(assetPath);
             OutputStream out = new FileOutputStream(destFile)) {

            byte[] buffer = new byte[BUFFER_SIZE];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }

            Log.i(TAG, "Copied asset file: " + assetPath + " -> " + destFile.getAbsolutePath());

        } catch (IOException e) {
            Log.e(TAG, "Failed to copy file: " + assetPath, e);
        }
    }
}