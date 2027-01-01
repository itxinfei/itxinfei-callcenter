package com.itxinfei.callcenter.platform.export.property;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 导入导出文件落盘配置，对应 itxinfei-callcenter.export.*
 * <p>
 * 历史问题（D-T13-06）：导出目录由 {@code ImportExportConstants.EXPORT_PATH} 静态常量决定，
 * 取值是 {@code FileUtil.getSysRootResourcePath()/config/download/}——fat jar 部署时即
 * 「jar 所在目录」，落点随部署位置漂移；且每次导出用 UUID 新文件名写一份，从不清理，
 * 随导出次数无限累积。
 * </p>
 * <p>
* 现状：目录改为可配（默认锚定 JVM 启动目录 {@code ${user.dir}/export-download}，可用环境变量
 * {@code ITXINFEI_CALLCENTER_EXPORT_DIR} 固定），导出完成后由 {@code ExportFileCleaner}
 * 按保留期清理旧文件。
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter.export")
public class ExportProperties {

    /**
     * 导出文件（含导入模板）落盘目录；末尾分隔符会被归一化掉
     */
    private String directory = "${user.dir}/export-download";

    /**
     * 导出文件保留时长（小时）；超过该时长的 .xlsx 会在下一次导出后被清理。
     * <p>
     * 取值 &lt;=0 表示关闭清理（仅落盘，不删旧文件）。
     */
    private long retentionHours = 24L;

    /**
     * 归一化后的导出目录（去掉末尾多余分隔符），供 {@code BeanExcelUtil} 拼接文件名使用
     */
    public String normalizedDirectory() {
        String dir = this.directory == null ? "" : this.directory.trim();
        while (dir.endsWith("/") || dir.endsWith("\\")) {
            dir = dir.substring(0, dir.length() - 1);
        }
        return dir;
    }
}
