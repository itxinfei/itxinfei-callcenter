package com.itxinfei.callcenter.platform.util.support.excel;

import java.io.File;

/**
 * 导出文件过期清理器（D-T13-06）
 * <p>
 * 只清理「导出目录本身」下的 {@code .xlsx} 文件，满足三点安全边界：
 * <ul>
 *     <li>不递归子目录——导出目录里不该有子目录，误删面可控；</li>
 *     <li>只认 {@code .xlsx} 后缀——目录内其他类型文件不动；</li>
 *     <li>按最后修改时间判定过期——正在写入/刚下载完的文件不会被误删。</li>
 * </ul>
 * 清理动作由导出流程在文件交付后触发，失败不影响主流程（返回删除条数，由调用方记日志）。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class ExportFileCleaner {

    /** 导出文件统一后缀 */
    private static final String XLSX_SUFFIX = ".xlsx";

    private ExportFileCleaner() {
    }

    /**
     * 清理目录下超过保留期的 .xlsx 文件
     *
     * @param dir           导出目录，null 或非目录直接返回 0
     * @param retentionHours 保留时长（小时）；&lt;=0 表示关闭清理
     * @return 实际删除的文件数
     */
    public static int cleanExpired(File dir, long retentionHours) {
        if (dir == null || !dir.isDirectory() || retentionHours <= 0L) {
            return 0;
        }
        long cutoff = System.currentTimeMillis() - retentionHours * 3600_000L;
        File[] files = dir.listFiles();
        if (files == null) {
            return 0;
        }
        int deleted = 0;
        for (File file : files) {
            if (!file.isFile()) {
                continue;
            }
            if (!file.getName().toLowerCase().endsWith(XLSX_SUFFIX)) {
                continue;
            }
            if (file.lastModified() < cutoff && file.delete()) {
                deleted++;
            }
        }
        return deleted;
    }
}
