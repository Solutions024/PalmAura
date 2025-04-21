package com.palm.aura;

import java.io.File;

import android.os.Bundle;
import android.util.Log;
import android.content.Context;
import androidx.appcompat.app.AppCompatActivity;
import com.palm.aura.utils.FileCopyUtils;
import com.api.stream.PalmSdk;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Log.d("MainActivity", "Creating View Main Activity View");
        copyModelAssets(MainActivity.this);
        initSdk();
    }

    private void initSdk() {
        PalmSdk.initialize();
        Log.d("MainActivity", "SDK Version: " + PalmSdk.getSdkVersion());
    }

    private void copyModelAssets(Context context) {
        FileCopyUtils.copyAssets(context, "models", new File(context.getFilesDir(), ""));
    }

    @Override
    protected void onDestroy() {
        Log.d("MainActivity", "Destroying View");
        super.onDestroy();
    }
}
