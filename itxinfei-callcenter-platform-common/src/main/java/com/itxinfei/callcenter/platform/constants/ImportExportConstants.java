package com.itxinfei.callcenter.platform.constants;

import com.itxinfei.callcenter.platform.util.FileUtil;

import java.io.File;

/**
 * 导入导出路径
 *
 * @author itxinfei（心飞为你飞）
 **/
public class ImportExportConstants {

    /** 导入文件夹 **/
    public static final String IMPORT_FOLDER = "import";

    /** 导入路径 **/
    public static final String IMPORT_PATH = FileUtil.getSysRootResourcePath() + File.separator + IMPORT_FOLDER + File.separator;

    /**
     * 导出/模板落盘目录已改为可配：由 {@code ExportProperties#getNormalizedDirectory()} 提供，
     * 默认锚定 JVM 启动目录、可用环境变量 {@code ITXINFEI_CALLCENTER_EXPORT_DIR} 固定，
     * 并配合 {@code ExportFileCleaner} 按保留期清理（D-T13-06）。
     * <p>
     * 原静态常量 {@code EXPORT_PATH}/{@code EXPORT_TEMPLATE_PATH}（取值 jar 同级 config/download）
     * 已删除——全仓引用点已切换，避免新代码再写到随部署位置漂移的目录。
     */

    /**
     * 单次导出行数上限：用户导出 / 监控结果导出 / 通话记录导出三处统一口径，
     * 避免同类操作两套上限（历史问题：仅 CDR 有 20000 上限，其余全量导出）
     */
    public static final int MAX_EXPORT_ROWS = 20000;

    /**
     * 导出超限统一文案；既适配 count 精确校验，也适配「按上限+1 探针」的近似判定
     *
     * @return 提示语
     */
    public static String exceedMessage() {
        return "当前筛选数据量超过单次导出上限 " + MAX_EXPORT_ROWS + " 条，请缩小时间范围或补充筛选条件";
    }

}
