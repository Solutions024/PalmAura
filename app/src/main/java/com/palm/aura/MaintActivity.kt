package com.palm.aura

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.palm.aura.utils.FileCopyUtils
import com.api.stream.PalmSdk
import java.io.File

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Log.d("MainActivity", "Creating View Main Activity View")
        copyModelAssets(this)
        initSdk()
    }

    private fun initSdk() {
        PalmSdk.initialize()
        Log.d("MainActivity", "SDK Version: ${PalmSdk.getSdkVersion()}")
    }

    private fun copyModelAssets(context: Context) {
        FileCopyUtils.copyAssets(context, "models", File(context.filesDir, ""))
    }

    override fun onDestroy() {
        Log.d("MainActivity", "Destroying View")
        super.onDestroy()
    }
}
