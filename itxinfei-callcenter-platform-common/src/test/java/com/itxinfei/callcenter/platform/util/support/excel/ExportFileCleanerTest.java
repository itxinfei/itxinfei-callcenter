package com.itxinfei.callcenter.platform.util.support.excel;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D-T13-06 导出文件过期清理器回归
 *
 * <p>钉住三条安全边界：只删本目录 .xlsx、按 mtime 判过期、不递归子目录；
 * 另覆盖关闭开关与异常入参。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class ExportFileCleanerTest {

    private static final long HOUR_MS = 3600_000L;

    @Test
    @DisplayName("过期 xlsx 被删除，未过期保留")
    void cleansOnlyExpiredXlsx(@TempDir File dir) throws IOException {
        File expired = new File(dir, "old.xlsx");
        File fresh = new File(dir, "new.xlsx");
        assertTrue(expired.createNewFile());
        assertTrue(fresh.createNewFile());
        assertTrue(expired.setLastModified(System.currentTimeMillis() - 48 * HOUR_MS));

        int deleted = ExportFileCleaner.cleanExpired(dir, 24L);

        assertEquals(1, deleted);
        assertFalse(expired.exists());
        assertTrue(fresh.exists());
    }

    @Test
    @DisplayName("非 xlsx 文件与子目录不受影响")
    void skipsOtherFilesAndSubDirs(@TempDir File dir) throws IOException {
        File txt = new File(dir, "note.txt");
        assertTrue(txt.createNewFile());
        assertTrue(txt.setLastModified(System.currentTimeMillis() - 48 * HOUR_MS));
        File sub = new File(dir, "sub");
        assertTrue(sub.mkdirs());
        File nested = new File(sub, "nested.xlsx");
        assertTrue(nested.createNewFile());
        assertTrue(nested.setLastModified(System.currentTimeMillis() - 48 * HOUR_MS));

        int deleted = ExportFileCleaner.cleanExpired(dir, 24L);

        assertEquals(0, deleted);
        assertTrue(txt.exists());
        assertTrue(nested.exists());
    }

    @Test
    @DisplayName("保留期 <=0 视为关闭清理")
    void disabledWhenRetentionNotPositive(@TempDir File dir) throws IOException {
        File expired = new File(dir, "old.xlsx");
        assertTrue(expired.createNewFile());
        assertTrue(expired.setLastModified(System.currentTimeMillis() - 48 * HOUR_MS));

        assertEquals(0, ExportFileCleaner.cleanExpired(dir, 0L));
        assertEquals(0, ExportFileCleaner.cleanExpired(dir, -1L));
        assertTrue(expired.exists());
    }

    @Test
    @DisplayName("目录不存在或为 null 时安全返回 0")
    void safeOnMissingDir() {
        assertEquals(0, ExportFileCleaner.cleanExpired(new File("not-exists-dir-ot34-dt13"), 24L));
        assertEquals(0, ExportFileCleaner.cleanExpired(null, 24L));
    }
}
