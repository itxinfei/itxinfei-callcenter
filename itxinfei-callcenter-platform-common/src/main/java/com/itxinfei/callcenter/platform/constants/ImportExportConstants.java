package com.itxinfei.callcenter.platform.constants;

import com.itxinfei.callcenter.platform.util.FileUtil;

import java.io.File;

/**
 * 导入导出路径
 *
 * @author mr.g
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

}
