package com.likefr.sqlstudio;

import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class SettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(android.graphics.Color.parseColor("#0D0D0D"));
        getWindow().setNavigationBarColor(android.graphics.Color.parseColor("#0D0D0D"));
        setContentView(R.layout.activity_settings);

        TextView tvVersion = findViewById(R.id.tvVersion);
        TextView tvBuildInfo = findViewById(R.id.tvBuildInfo);
        try {
            PackageInfo pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            String versionName = pInfo.versionName != null ? pInfo.versionName : "1.0.0";
            tvVersion.setText("v" + versionName);
            tvBuildInfo.setText("build." + pInfo.versionCode);
        } catch (Exception e) {
            tvVersion.setText("v1.0.0");
            tvBuildInfo.setText("build.xxxxx");
        }
    }
}
