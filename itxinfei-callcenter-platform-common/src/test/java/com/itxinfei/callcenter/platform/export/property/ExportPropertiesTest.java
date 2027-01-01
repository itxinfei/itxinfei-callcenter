package com.itxinfei.callcenter.platform.export.property;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * D-T13-06 导出落盘配置回归：默认值与目录归一化
 *
 * @author itxinfei（心飞为你飞）
 */
class ExportPropertiesTest {

    @Test
    @DisplayName("默认落盘目录锚定 JVM 启动目录，保留期 24 小时")
    void defaults() {
        ExportProperties properties = new ExportProperties();
        assertEquals("${user.dir}/export-download", properties.getDirectory());
        assertEquals(24L, properties.getRetentionHours());
    }

    @Test
    @DisplayName("目录末尾分隔符被归一化，避免拼接出双分隔符路径")
    void normalizedDirectoryStripsTrailingSeparators() {
        ExportProperties properties = new ExportProperties();

        properties.setDirectory("/data/export/");
        assertEquals("/data/export", properties.normalizedDirectory());

        properties.setDirectory("D:\\runtime\\export\\\\");
        assertEquals("D:\\runtime\\export", properties.normalizedDirectory());

        properties.setDirectory("  /data/export  ");
        assertEquals("/data/export", properties.normalizedDirectory());
    }
}
