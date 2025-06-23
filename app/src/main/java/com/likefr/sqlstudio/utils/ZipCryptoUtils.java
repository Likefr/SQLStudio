package com.likefr.sqlstudio.utils;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class ZipCryptoUtils {

    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES";
        public static final String KEY = "laksjgutioplaksd";

    /**
     * 加密 ZIP 文件为 .dat 格式
     *
     * @param key         加密密钥（16 字节）
     * @param inputFile   原始 ZIP 文件
     * @param outputFile  输出的加密文件
     */
    public static void encrypt(String key, File inputFile, File outputFile) throws Exception {
        doCrypto(Cipher.ENCRYPT_MODE, key, inputFile, outputFile);
    }

    /**
     * 解密 .dat 文件为 ZIP
     *
     * @param key          解密密钥（必须与加密时一致）
     * @param inputFile    加密的 .dat 文件
     * @param outputFile   输出的 ZIP 文件
     */
    public static void decrypt(String key, File inputFile, File outputFile) throws Exception {
        doCrypto(Cipher.DECRYPT_MODE, key, inputFile, outputFile);
    }

    /**
     * 执行加/解密操作
     */
    private static void doCrypto(int cipherMode, String key, File inputFile, File outputFile) throws Exception {
        SecretKeySpec keySpec = new SecretKeySpec(key.getBytes(), ALGORITHM);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(cipherMode, keySpec);

        FileInputStream fis = new FileInputStream(inputFile);
        FileOutputStream fos = new FileOutputStream(outputFile);
        byte[] buffer = new byte[1024];
        int bytesRead;
        while ((bytesRead = fis.read(buffer)) != -1) {
            byte[] processed = cipher.update(buffer, 0, bytesRead);
            if (processed != null) {
                fos.write(processed);
            }
        }
        byte[] finalBytes = cipher.doFinal();
        if (finalBytes != null) {
            fos.write(finalBytes);
        }

        fis.close();
        fos.close();
    }

    /**
     * 将目录打包为 ZIP
     *
     * @param sourceDir 要压缩的目录
     * @param zipFile   输出的 ZIP 文件
     */
    public static void zipDirectory(File sourceDir, File zipFile) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(zipFile);
             ZipOutputStream zos = new ZipOutputStream(fos)) {
            zipDir(sourceDir, sourceDir, zos, "");
        }
    }

    private static void zipDir(File rootDir, File currentDir, ZipOutputStream zos, String parent) throws IOException {
        for (File file : currentDir.listFiles()) {
            String entryName = parent + file.getName();
            if (file.isDirectory()) {
                zos.putNextEntry(new ZipEntry(entryName + "/"));
                zipDir(rootDir, file, zos, entryName + "/");
                zos.closeEntry();
            } else {
                zos.putNextEntry(new ZipEntry(entryName));
                try (FileInputStream fis = new FileInputStream(file)) {
                    byte[] buffer = new byte[1024];
                    int len;
                    while ((len = fis.read(buffer)) > 0) {
                        zos.write(buffer, 0, len);
                    }
                }
                zos.closeEntry();
            }
        }
    }

    /**
     * 解密并返回 ZIP 输入流
     *
     * @param key           解密密钥
     * @param encryptedIs   加密的 .dat 文件输入流
     * @return              解密后的 ZIP 输入流
     */
    public static InputStream decryptAndGetStream(String key, InputStream encryptedIs) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] dataBuffer = new byte[1024];
        int len;
        while ((len = encryptedIs.read(dataBuffer)) != -1) {
            buffer.write(dataBuffer, 0, len);
        }
        encryptedIs.close();

        byte[] decryptedData = decrypt(key, buffer.toByteArray());
        return new java.io.ByteArrayInputStream(decryptedData);
    }

    private static byte[] decrypt(String key, byte[] encryptedData) throws Exception {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key.getBytes(), ALGORITHM));
        return cipher.doFinal(encryptedData);
    }

}
