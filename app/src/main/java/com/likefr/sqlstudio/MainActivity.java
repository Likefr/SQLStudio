package com.likefr.sqlstudio;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import com.likefr.sqlstudio.controller.X5WebViewActivity;

public class MainActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private Handler handler;
    private Context mContext;
    public static boolean isLaunch = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

//        recyclerView = findViewById(R.id.recyclerView);
//        recyclerView.setLayoutManager(new LinearLayoutManager(this));
//        adapter = new BookAdapter();
//        recyclerView.setAdapter(adapter);

//        this.init();
//        finish();
    }


    public void init() {
        mContext = MainActivity.this;
//        X5WebViewActivity.loadUrl(this, "file:///android_asset/index.html", "SQL Studio");
        X5WebViewActivity.loadUrl(this, "http://192.168.31.120:8080", "SQL Studio");

//        String authority = getPackageName() + ".zipresourceprovider";
//        String url = "content://" + authority + "/index.html";

//        X5WebViewActivity.loadUrl(this, url, "SQL Studio");
    }


    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_connect) {
            return true;
        }
        return super.onOptionsItemSelected(item);
    }


    public static void start(Context context) {
        context.startActivity(new Intent(context, MainActivity.class));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isLaunch = false;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            return true;//返回true不在往下运行
        }
        return super.onKeyDown(keyCode, event);
    }
}
