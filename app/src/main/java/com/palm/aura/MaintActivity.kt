package com.palm.aura

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.api.stream.PalmSdk
import com.palm.aura.utils.FileCopyUtils
import dagger.hilt.android.AndroidEntryPoint
import java.io.File

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Log.d("MainActivity", "Creating View Main Activity View")
        copyModelAssets(this)
        initSdk()
//        onBackPressedDispatcher.addCallback(this,
//            object : OnBackPressedCallback(true) {
//                override fun handleOnBackPressed() {}
//            }
//        )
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
