package com.itxinfei.callcenter.platform.constants;

import com.itxinfei.callcenter.platform.util.FileUtil;

import java.io.File;

/**
 * 导入导出路径
 *
 * @author itxinfei
 **/
public class ImportExportConstants {

    /** 导入文件夹 **/
    public static final String IMPORT_FOLDER = "import";

    /** 导出文件夹 **/
    public static final String EXPORT_FOLDER = "download";

    /** 导出模板文件夹 **/
    public static final String EXPORT_TEMPLATE_FOLDER = "download";

    /** 导入路径 **/
    public static final String IMPORT_PATH = FileUtil.getSysRootResourcePath() + File.separator + IMPORT_FOLDER + File.separator;

    /** 导出路径 **/
    public static final String EXPORT_PATH = FileUtil.getSysRootResourcePath() + File.separator + EXPORT_FOLDER + File.separator;

    /** 模板导出路径 **/
    public static final String EXPORT_TEMPLATE_PATH = FileUtil.getSysRootResourcePath() + File.separator + EXPORT_TEMPLATE_FOLDER + File.separator;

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
