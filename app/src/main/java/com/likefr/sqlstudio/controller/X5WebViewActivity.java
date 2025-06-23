package com.likefr.sqlstudio.controller;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.*;
import android.util.Log;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.likefr.sqlstudio.MainActivity;
import com.likefr.sqlstudio.R;
import com.likefr.sqlstudio.config.FullscreenHolder;
import com.likefr.sqlstudio.config.MyJavascriptInterface;
import com.likefr.sqlstudio.config.MyWebChromeClient;
import com.likefr.sqlstudio.config.WebProgress;
import com.likefr.sqlstudio.inteface.OnConnectResultListener;
import com.likefr.sqlstudio.inteface.OnExportResultListener;
import com.likefr.sqlstudio.inteface.OnQueryResultListener;
import com.likefr.sqlstudio.services.IX5WebPageView;
import com.likefr.sqlstudio.services.MyX5WebChromeClient;
import com.likefr.sqlstudio.services.MyX5WebViewClient;
import com.likefr.sqlstudio.sqlModel.PostgreSql;
import com.likefr.sqlstudio.utils.CheckNetwork;
import com.likefr.sqlstudio.utils.DBConfigManager;
import com.likefr.sqlstudio.utils.StatusBarUtil;
import com.likefr.sqlstudio.utils.WebTools;
import com.tencent.smtt.sdk.ValueCallback;
import com.tencent.smtt.sdk.WebView;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 使用 tencent x5 内核处理
 * 1、放入对应jar
 * 2、application 初始化
 * 3、gradle ndk配置
 * 4、jniLibs 配置
 * 5、添加权限 READ_PHONE_STATE
 * 6、getWindow().setFormat(PixelFormat.TRANSLUCENT);
 *
 * @author Likefr
 */
public class X5WebViewActivity extends AppCompatActivity implements IX5WebPageView {

    // 进度条
    private WebProgress mProgressBar;
    public WebView webView;
    // 全屏时视频加载view
    private FrameLayout videoFullView;
    // 加载视频相关
    private MyX5WebChromeClient mWebChromeClient;
    // 网页链接
    private String mUrl;
    private String mTitle;
    private Handler handler;
    private LinearLayout sidebar;
    private boolean isSidebarOpen = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_webview_x5);
        getWindow().setFormat(PixelFormat.TRANSLUCENT);
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
        }
        sidebar = findViewById(R.id.sidebar);
        getIntentData();
        initTitle();
        initHandler();
//        toggleSidebar();
        initWebView();
        webView.loadUrl(mUrl);
        getDataFromBrowser(getIntent());

    }

    private void getIntentData() {
        mUrl = getIntent().getStringExtra("mUrl");
        mTitle = getIntent().getStringExtra("mTitle");
    }


    private void initTitle() {
        StatusBarUtil.setColor(this, ContextCompat.getColor(this, R.color.purple_500), 0);
        mProgressBar = findViewById(R.id.pb_progress);
        mProgressBar.setColor(ContextCompat.getColor(this, R.color.purple_200), ContextCompat.getColor(this, R.color.purple_500));
        mProgressBar.show();
        webView = findViewById(R.id.webview_detail);

//        mTitleToolBar = findViewById(R.id.title_tool_bar);
//        tvGunTitle = findViewById(R.id.tv_gun_title);
//        initToolBar();
    }

    private void initToolBar() {
//        setSupportActionBar(mTitleToolBar);
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            //去除默认Title显示
            actionBar.setDisplayShowTitleEnabled(false);
        }
        setTitle(mTitle);
    }


    private void initWebView() {
        com.tencent.smtt.sdk.WebSettings ws = webView.getSettings();
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null); // 开启硬件加速
        // 网页内容的宽度自适应屏幕
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        // 保存表单数据
        ws.setSaveFormData(true);
        ws.setAppCacheEnabled(true); // 启用缓存
        // 是否应该支持使用其屏幕缩放控件和手势缩放
        ws.setSupportZoom(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        // 启动应用缓存
        ws.setAppCacheEnabled(true);
        // 设置缓存模式
        ws.setCacheMode(com.tencent.smtt.sdk.WebSettings.LOAD_DEFAULT);
        // setDefaultZoom  api19被弃用
        // 设置此属性，可任意比例缩放。
        ws.setUseWideViewPort(true);
        // 告诉WebView启用JavaScript执行。默认的是false。
        ws.setJavaScriptEnabled(true);
        //  页面加载好以后，再放开图片
        ws.setBlockNetworkImage(false);
        // 使用localStorage则必须打开
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setAllowFileAccessFromFileURLs(true);
        ws.setAllowUniversalAccessFromFileURLs(true);
        // 排版适应屏幕
        ws.setLayoutAlgorithm(com.tencent.smtt.sdk.WebSettings.LayoutAlgorithm.NARROW_COLUMNS);
        // WebView是否新窗口打开(加了后可能打不开网页)
        ws.setSupportMultipleWindows(true);

        // webview从5.0开始默认不允许混合模式,https中不能加载http资源,需要设置开启。MIXED_CONTENT_ALWAYS_ALLOW
        ws.setMixedContentMode(com.tencent.smtt.sdk.WebSettings.LOAD_NORMAL);
        /** 设置字体默认缩放大小(改变网页字体大小,setTextSize  api14被弃用)*/
        ws.setTextZoom(100);
        // 与js交互
        webView.addJavascriptInterface(new MyJavascriptInterface(this, this.webView, this.handler), "vue_Android");

        mWebChromeClient = new MyX5WebChromeClient(this);
        webView.setWebChromeClient(mWebChromeClient);
        webView.setWebViewClient(new MyX5WebViewClient(this));
    }

    private void toggleSidebar() {
        if (isSidebarOpen) {
            // 收缩侧边栏
            Animation slideOut = AnimationUtils.loadAnimation(this, R.anim.slide_out_left);
            sidebar.startAnimation(slideOut);
            sidebar.setVisibility(View.GONE);
            isSidebarOpen = false;
        } else {
            // 展开侧边栏
            Animation slideIn = AnimationUtils.loadAnimation(this, R.anim.slide_in_left);
            sidebar.startAnimation(slideIn);
            sidebar.setVisibility(View.VISIBLE);
            isSidebarOpen = true;
        }
    }
    private void initHandler() {

        handler = new Handler(Looper.getMainLooper()) {

            @Override
            public void handleMessage(Message msg) {
                switch (msg.what) {
                    case 4:
                        JSONObject obj = (JSONObject) msg.obj;
                        // 更新全局配置
                        PostgreSql.ip = obj.getString("ip");
                        PostgreSql.port = obj.getString("port");
                        PostgreSql.database = obj.getString("database");
                        PostgreSql.user = obj.getString("user");
                        PostgreSql.pw = obj.getString("password");

                        PostgreSql.connectDataBase(new OnConnectResultListener() {
                            @Override
                            public void onSuccess() {
//                            Toast.makeText(X5WebViewActivity.this, "连接成功", Toast.LENGTH_SHORT).show();

                                // 保存本次连接信息
                                DBConfigManager configManager = new DBConfigManager(X5WebViewActivity.this);
                                configManager.saveLastConnectionConfig();

                                // 同时加入历史记录
                                JSONObject config = new JSONObject();
                                config.put("ip", PostgreSql.ip);
                                config.put("port", PostgreSql.port);
                                config.put("database", PostgreSql.database);
                                config.put("user", PostgreSql.user);
                                config.put("password", PostgreSql.pw);
                                configManager.addHistoryConnection(config);
                                restoreHistory();
                                initConnectSuccess(true);
                            }

                            @Override
                            public void onError(Exception e) {
                                Toast.makeText(X5WebViewActivity.this, "连接失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                Log.e("PostgreSql", "连接异常", e);
                                initConnectSuccess(false);
                            }
                        });
                        break;

                    case 5:
                        String exeSql = (String) msg.obj;
                        // 执行sql
                        PostgreSql.testQuery(new OnQueryResultListener() {
                            @Override
                            public void onResult(List data) {
                                emitExecuteSqlDataResult(data, exeSql);
//                            WebTools.showToast("执行成功: 共" + data.size() + " 条数据");
                            }

                            @Override
                            public void onError(Exception exception) {
                                WebTools.showToast("" + exception.getLocalizedMessage());
                            }
                        }, exeSql);
                        break;

                    case 6:
                        JSONObject indexConnectObj = (JSONObject) msg.obj;
                        // 更新全局配置
                        PostgreSql.ip = indexConnectObj.getString("ip");
                        PostgreSql.port = indexConnectObj.getString("port");
                        PostgreSql.database = indexConnectObj.getString("database");
                        PostgreSql.user = indexConnectObj.getString("user");
                        PostgreSql.pw = indexConnectObj.getString("password");

                        PostgreSql.connectDataBase(new OnConnectResultListener() {
                            @Override
                            public void onSuccess() {
                                connectSuccess(indexConnectObj.toJSONString());
                            }

                            @Override
                            public void onError(Exception e) {
                                connectSuccess(null);
                            }
                        });
                        break;
                    case 7:

                        PostgreSql.exportToCSV((String) msg.obj, "bBook", new OnExportResultListener() {
                            @Override
                            public void onSuccess(String filePath) {
                                Toast.makeText(X5WebViewActivity.this, "导出成功: " + filePath, Toast.LENGTH_LONG).show();
                            }

                            @Override
                            public void onError(Exception e) {
                                Toast.makeText(X5WebViewActivity.this, "导出失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        });
                        break;

                    case 8:
                        PostgreSql.exportTableToSQL((String) msg.obj, (String) msg.obj + new Date().getTime(), new OnExportResultListener() {
                            @Override
                            public void onSuccess(String filePath) {
                                Toast.makeText(X5WebViewActivity.this, "导出SQL成功: " + filePath, Toast.LENGTH_LONG).show();
                            }

                            @Override
                            public void onError(Exception e) {
                                Toast.makeText(X5WebViewActivity.this, "导出SQL失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        });

                        break;
                }

            }
        };
    }

    @Override
    public void showWebView() {
        webView.setVisibility(View.VISIBLE);
    }

    @Override
    public void hindWebView() {
        webView.setVisibility(View.INVISIBLE);
    }

    @Override
    public void fullViewAddView(View view) {
        FrameLayout decor = (FrameLayout) getWindow().getDecorView();
        videoFullView = new FullscreenHolder(this);
        videoFullView.addView(view);
        decor.addView(videoFullView);
    }

    @Override
    public void showVideoFullView() {
        videoFullView.setVisibility(View.VISIBLE);
    }

    @Override
    public void hindVideoFullView() {
        videoFullView.setVisibility(View.GONE);
    }

    @Override
    public void startProgress(int newProgress) {
        mProgressBar.setWebProgress(newProgress);
    }

    /**
     * android与js交互：
     * 前端注入js代码：不能加重复的节点，不然会覆盖
     * 前端调用js代码
     */


    // 加载完成
    @Override
    public void onPageFinished(WebView view, String url) {
        if (!CheckNetwork.isNetworkConnected(this)) {
            mProgressBar.hide();
        }

        // 获取源码
//        loadWebsiteSourceCodeJS();
//        onPageStarted(view,url);
//        loadImageClickJS();
//        loadTextClickJS();
//        loadCallJS();
        if (url.contains("/history") && view.getProgress() >= 100) {
//            WebTools.showToast("刷新首页");
            this.restoreHistory();
        }
    }

    // 恢复连接历史
    public void restoreHistory() {
        DBConfigManager configManager = new DBConfigManager(this);
        List<JSONObject> historyConnectionList = configManager.getHistoryConnectionList();
        loadJs("javascript:window.connectHistoryList(" + JSON.toJSON(historyConnectionList) + ")");
    }


    public void connectSuccess(String value) {
        loadJs("javascript:window.connectSuccess(" + value + ")");
    }

    public void initConnectSuccess(Boolean state) {
        loadJs("javascript:window.initConnectSuccess(" + state + ")");
    }

    public void emitExecuteSqlDataResult(List list, String execSql) {
        Map<String, Object> result = new HashMap<>();
        result.put("type", "result");
        result.put("input", execSql);
        result.put("output", list);
        loadJs("javascript:window.sqlDataResult(" + JSON.toJSON(result) + ")");
    }

    @Override
    public void onPageStarted(WebView view, String url) {
        Log.i("vuetest 开始获取视频", url);
//        loadWebsiteSourceCodeJS();
//        loadCallJS();
    }


    /**
     * 处理是否唤起三方app
     */
    @Override
    public boolean isOpenThirdApp(String url) {
        return WebTools.handleThirdApp(this, url);
    }

    /**
     * 前端注入JS：
     * 这段js函数的功能就是，遍历所有的img节点，并添加onclick函数，函数的功能是在图片点击的时候调用本地java接口并传递url过去
     */
    private void loadImageClickJS() {
        loadJs("javascript:(function(){" +
                "var objs = document.getElementsByTagName(\"img\");" +
                "for(var i=0;i<objs.length;i++)" +
                "{" +
                "objs[i].onclick=function(){window.vue_Android.imageClick(this.getAttribute(\"src\"));}" +
                "}" +
                "})()");
    }

    /**
     * 前端注入JS：
     * 遍历所有的<li>节点,将节点里的属性传递过去(属性自定义,用于页面跳转)
     */
    private void loadTextClickJS() {
        loadJs("javascript:(function(){" +
                "var objs =document.getElementsByTagName(\"li\");" +
                "for(var i=0;i<objs.length;i++)" +
                "{" +
                "objs[i].onclick=function(){" +
                "window.vue_Android.textClick(this.getAttribute(\"type\"),this.getAttribute(\"item_pk\"));}" +
                "}" +
                "})()");
    }

    /**
     * 传应用内的数据给html，方便html处理
     */
    private void loadCallJS() {
        // 无参数调用
        loadJs("javascript:window.$setValue('android传入到网页里的数据，有参')");
    }

    /**
     * get website source code
     * 获取网页源码
     */
    private void loadWebsiteSourceCodeJS() {
        loadJs("javascript:window.injectedObject.showSource(document.getElementsByTagName('html')[0].innerHTML);");
    }

    /**
     * 4.4以上可用 evaluateJavascript 效率高
     */
    public void loadJs(String jsString) {
        if (Build.VERSION.SDK_INT >= 19) {
            webView.evaluateJavascript(jsString, new ValueCallback<String>() {
                @Override
                public void onReceiveValue(String value) {//js与native交互的回调函数
                }
            });
        } else {
            webView.loadUrl(jsString);
        }
    }

    /**
     * 全屏时按返加键执行退出全屏方法
     */
    public void hideCustomView() {
        mWebChromeClient.onHideCustomView();
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
    }

    @Override
    public FrameLayout getVideoFullView() {
        return videoFullView;
    }

    @Override
    public View getVideoLoadingProgressView() {
        return LayoutInflater.from(this).inflate(R.layout.video_loading_progress, null);
    }

    @Override
    public void onReceivedTitle(com.tencent.smtt.sdk.WebView view, String title) {
//        setTitle(title);
    }

    @Override
    public void startFileChooserForResult(Intent intent, int requestCode) {
        startActivityForResult(intent, requestCode);
    }

    /**
     * 上传图片之后的回调
     */
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent intent) {
        super.onActivityResult(requestCode, resultCode, intent);
        if (requestCode == MyWebChromeClient.FILECHOOSER_RESULTCODE) {
            mWebChromeClient.mUploadMessage(intent, resultCode);
        } else if (requestCode == MyWebChromeClient.FILECHOOSER_RESULTCODE_FOR_ANDROID_5) {
            mWebChromeClient.mUploadMessageForAndroid5(intent, resultCode);
        }
    }


    /**
     * 使用singleTask启动模式的Activity在系统中只会存在一个实例。
     * 如果这个实例已经存在，intent就会通过onNewIntent传递到这个Activity。
     * 否则新的Activity实例被创建。
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        getDataFromBrowser(intent);
    }

    /**
     * 作为三方浏览器打开传过来的值
     * Scheme: https
     * host: www.jianshu.com
     * path: /p/1cbaf784c29c
     * url = scheme + "://" + host + path;
     */
    private void getDataFromBrowser(Intent intent) {
        Uri data = intent.getData();
        if (data != null) {
            try {
                String scheme = data.getScheme();
                String host = data.getHost();
                String path = data.getPath();
                String text = "Scheme: " + scheme + "\n" + "host: " + host + "\n" + "path: " + path;
                Log.e("data", text);
                String url = scheme + "://" + host + path;
                webView.loadUrl(url);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * 直接通过三方浏览器打开时，回退到首页
     */
    public void handleFinish() {
        supportFinishAfterTransition();
        if (!MainActivity.isLaunch) {
            MainActivity.start(this);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            //全屏播放退出全屏
            if (mWebChromeClient.inCustomView()) {
                hideCustomView();
                return true;

                //返回网页上一页
            } else if (webView.canGoBack()) {
                webView.goBack();
                return true;

                //退出网页
            } else {
                this.finish();
//                handleFinish();
            }
        }
        return false;
    }

    @Override
    protected void onPause() {
        super.onPause();
        webView.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        webView.onResume();
        // 支付宝网页版在打开文章详情之后,无法点击按钮下一步
        webView.resumeTimers();
        // 设置为横屏
        if (getRequestedOrientation() != ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }
    }

    @Override
    protected void onDestroy() {
        if (videoFullView != null) {
            videoFullView.removeAllViews();
        }
        if (webView != null) {
            ViewGroup parent = (ViewGroup) webView.getParent();
            if (parent != null) {
                parent.removeView(webView);
            }
            webView.removeAllViews();
            webView.loadDataWithBaseURL(null, "", "text/html", "utf-8", null);
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    /**
     * 打开网页:
     *
     * @param mContext 上下文
     * @param mUrl     要加载的网页url
     * @param mTitle   标题
     */
    public static void loadUrl(Context mContext, String mUrl, String mTitle) {
        Intent intent = new Intent(mContext, X5WebViewActivity.class);
        intent.putExtra("mUrl", mUrl);
        intent.putExtra("mTitle", mTitle == null ? "加载中..." : mTitle);
        mContext.startActivity(intent);
    }

}
