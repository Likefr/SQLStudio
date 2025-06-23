package com.likefr.sqlstudio.config;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Message;
import android.text.TextUtils;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.widget.Toast;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.likefr.sqlstudio.utils.WebTools;
import com.tencent.smtt.sdk.ValueCallback;
import com.tencent.smtt.sdk.WebView;

/**
 * @author: likefr
 * @desc: js通信接口
 * @date: 2022/11/17
 */

public class MyJavascriptInterface {

    private Context context;
    private WebView webView;
    private Handler handler;

    public MyJavascriptInterface(Context context, WebView webView, Handler handler) {
        this.context = context;
        this.webView = webView;
        this.handler = handler;
    }
    /**
     * 网页使用的js方法无参数
     */
    @JavascriptInterface
    public void startFunction() {
        Log.e("vuetest", "----无参");
        Toast.makeText(context, "----无参", Toast.LENGTH_SHORT).show();

    }

    /**
     * 网页使用的js，方法有参数，且参数名为data
     *
     * @param data 网页js里的参数名
     */
    @JavascriptInterface
    public void startFunction(String data) {
        Log.e("vuetest", "----有参方法: " + data);
        WebTools.showToast("----有参方法: " + data);
    }

    /**
     * 前端代码嵌入js：
     * imageClick 名应和js函数方法名一致
     *
     * @param src 图片的链接
     */
    @JavascriptInterface
    public void imageClick(String src) {
        Log.e("imageClick", "----点击了图片");
        Log.e("---src", src);
        WebTools.showToast(src);
    }

    /**
     * 前端代码嵌入js
     * 遍历<li>节点
     *
     * @param type    <li>节点下type属性的值
     * @param item_pk item_pk属性的值
     */
    @JavascriptInterface
    public void textClick(String type, String item_pk) {
        if (!TextUtils.isEmpty(type) && !TextUtils.isEmpty(item_pk)) {
            Log.e("textClick", "----点击了文字");
            Log.e("type", type);
            Log.e("item_pk", item_pk);
            WebTools.showToast("type: " + type + ", item_pk:" + item_pk);
        }
    }

    /**
     * 连接数据库到历史
     */
    @JavascriptInterface
    public void sqlConnect(String strJson) {
        JSONObject jsonObject = JSON.parseObject(strJson);
        Message msg = new Message();
        msg.what = 4;
        msg.obj = jsonObject;
        handler.sendMessage(msg);
    }


    /**
     * 开启postgresql 连接实例
     */
    @JavascriptInterface
    public void pgConnect(String map) {
        JSONObject jsonObject = JSON.parseObject(map);
        Message msg = new Message();
        msg.what = 6;
        msg.obj = jsonObject;
        handler.sendMessage(msg);
    }

    /**
     * 导出成csv格式的数据
     */
    @JavascriptInterface
    public void exportToCSV(String sql) {
        Message msg = new Message();
        msg.what = 7;
        msg.obj = sql;
        handler.sendMessage(msg);
    }
    /**
     * 导出标准的sql文件
     */
    @JavascriptInterface
    public void exportToSQL(String table) {
        Message msg = new Message();
        msg.what = 8;
        msg.obj = table;
        handler.sendMessage(msg);
    }


    /**
     * sql执行
     * @param strSql sql
     */
    @JavascriptInterface
    public boolean executeSql(String strSql) {
        Message msg = new Message();
        msg.what = 5;
        msg.obj = strSql;
        handler.sendMessage(msg);
        return true;
    }

    @JavascriptInterface
    public void loadCallJS() {
//        loadJs("javascript:window.$setValue('android传入到网页里的数据，有参')");
        Message msg = new Message();
        msg.what = 2;
        msg.obj = "handler  wfr";
        Log.i("vuetest--html", "success: " + msg.obj.toString());
        handler.sendMessage(msg);
    }

//    @JavascriptInterface
//    public void loadPlay(String url) {
//        Log.i("vuetest loadPlay", url);
//        Intent intent = new Intent(context, M3u8Video.class);
//        intent.putExtra("m3u8", url);
//        intent.putExtra("title", "播放器");
//        Log.i("vuetest loadPlay", url);
//        //也可以用这种方式传递.
//        context.startActivity(intent);
//    }



    private void loadJs(String jsString) {
        webView.loadUrl(jsString);
        if (Build.VERSION.SDK_INT >= 19) {
            Log.i("vuetest--html >19", jsString.toString());
            webView.evaluateJavascript(jsString, new ValueCallback<String>() {
                @Override
                public void onReceiveValue(String value) {//js与native交互的回调函数
                    Log.d("vuetest", "value=" + value + "--" + jsString);
                }
            });
        } else {
            Log.i("vuetest--html <19", jsString.toString());
            webView.loadUrl(jsString);
        }
    }
}
