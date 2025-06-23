package com.hg.sqlstudio;

import com.likefr.sqlstudio.utils.ZipCryptoUtils;
import org.junit.Test;

import java.io.File;

import static org.junit.Assert.assertEquals;

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
public class ExampleUnitTest {
    @Test
    public void addition_isCorrect() {
        assertEquals(4, 2 + 2);
    }



    @Test
    public void datFile () throws Exception {
        File webDir = new File("F:\\Desktop\\Project\\SQLStudio\\app\\src\\main\\assets");
        File zipFile = new File("F:\\Desktop\\Project\\SQLStudio\\app\\src\\main\\web.zip");
        ZipCryptoUtils.zipDirectory(webDir, zipFile);
        System.out.println("压缩完成");

        File datFile = new File("F:\\Desktop\\Project\\SQLStudio\\app\\src\\main\\web.dat");

        ZipCryptoUtils.encrypt(ZipCryptoUtils.KEY, zipFile, datFile);
        System.out.println("加密完成");
    }
}
