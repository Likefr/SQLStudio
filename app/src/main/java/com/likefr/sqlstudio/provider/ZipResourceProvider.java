package com.likefr.sqlstudio.provider;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import androidx.annotation.NonNull;
import com.likefr.sqlstudio.utils.ZipCryptoUtils;

import java.io.*;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class ZipResourceProvider extends ContentProvider {

    private static final String TAG = "ZipResourceProvider";
    private Map<String, byte[]> zipEntries = new HashMap<>();

    @Override
    public boolean onCreate() {
        try {
            // Step 1: 打开加密文件 web.dat
            InputStream encryptedIs = getContext().getAssets().open("web.dat");

            // Step 2: 使用密钥解密 ZIP 数据流
            String decryptionKey = ZipCryptoUtils.KEY; // 必须与加密时一致
            InputStream decryptedIs = ZipCryptoUtils.decryptAndGetStream(decryptionKey, encryptedIs);

            // Step 3: 加载解密后的 ZIP 数据到内存
            loadZipToMemory(decryptedIs);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load encrypted zip file", e);
        }
        return true;
    }


    private void loadZipToMemory(java.io.InputStream is) throws IOException {
        ZipInputStream zis = new ZipInputStream(is);
        ZipEntry entry;
        while ((entry = zis.getNextEntry()) != null) {
            if (entry.isDirectory()) {
                continue;
            }

            byte[] buffer = new byte[1024];
            int len;
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            while ((len = zis.read(buffer)) > 0) {
                byteArrayOutputStream.write(buffer, 0, len);
            }
            zipEntries.put(entry.getName(), byteArrayOutputStream.toByteArray());
            zis.closeEntry();
        }
        zis.close();
    }

@Override
public ParcelFileDescriptor openFile(@NonNull Uri uri, @NonNull String mode) throws FileNotFoundException {
    String path = uri.getPath(); // 获取完整路径，如 "/com.likefr.sqlstudio.zipresourceprovider/static/css/556.008e3d97.css"

    // 截断开头的 "/com.likefr.sqlstudio.zipresourceprovider" 部分
    String authority = getContext().getPackageName() + ".zipresourceprovider";
    String expectedPrefix = "/" + authority;

    if (path.startsWith(expectedPrefix)) {
        path = path.substring(expectedPrefix.length());
    }

    String assetName = path.startsWith("/") ? path.substring(1) : path; // 去掉开头斜杠

    if (!zipEntries.containsKey(assetName)) {
        throw new FileNotFoundException("Asset not found: " + assetName);
    }

    try {
        File tmpFile = File.createTempFile("asset_", ".tmp", getContext().getCacheDir());
        FileOutputStream fos = new FileOutputStream(tmpFile);
        fos.write(zipEntries.get(assetName));
        fos.close();

        return ParcelFileDescriptor.open(tmpFile, ParcelFileDescriptor.MODE_READ_ONLY);
    } catch (IOException e) {
        throw new RuntimeException(e);
    }
}


    // 其他方法可以返回 null 或默认实现
    @Override
    public String getType(@NonNull Uri uri) {
        return null;
    }

    @Override
    public Uri insert(@NonNull Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(@NonNull Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(@NonNull Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public Cursor query(@NonNull Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    // 自定义 ByteArrayOutputStream
    static class ByteArrayOutputStream extends java.io.ByteArrayOutputStream {
        public ByteArrayOutputStream() {
        }
    }
}
