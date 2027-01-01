package com.itxinfei.callcenter.platform.util;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.io.FileTypeUtil;
import cn.hutool.core.io.IORuntimeException;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.io.file.FileNameUtil;
import cn.hutool.core.util.*;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.servlet.JakartaServletUtil;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Cleanup;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;
import com.itxinfei.callcenter.platform.constants.StringPool;

import java.io.*;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 文件工具类
 *
 * @author itxinfei（心飞为你飞）
 **/
@Slf4j
public class FileUtil extends cn.hutool.core.io.FileUtil {

    /**
     * 创建文件夹，如果文件夹存在则对文件夹重命名后创建，会把新的文件夹返回
     *
     * @author itxinfei（心飞为你飞）
     * @param dir 目录
     * @return 创建的目录
     **/
    public static File mkdirCycle(File dir) {
        return mkdirCycle(dir,0);
    }

    /**
     * 创建文件夹，如果文件夹存在则对文件夹重命名后创建，会把新的文件夹返回
     *
     * @author itxinfei（心飞为你飞）
     * @param dir 目录
     * @param index 文件重命名后缀下标
     * @return 创建的目录
     **/
    private static File mkdirCycle(File dir,int index) {
        if (dir.exists()){
            String path = dir.getAbsolutePath();
            if (index!=0){
                path = path.substring(0,path.length()-((index+"").length()+2));
            }
            index++;
            return mkdirCycle(new File(path+"("+index+")"),index);
        }else {
            return mkdir(dir);
        }
    }

    /**
     * 文件删除
     *
     * @author itxinfei（心飞为你飞）
     * @param file 文件
     **/
    public static void deleteFile(File file){
        try{
            if(del(file)){
                log.info( "{}文件删除成功！", file.getAbsolutePath());
            }else{
                log.info( "{}文件不存在！", file.getAbsolutePath());
            }
        }catch(IORuntimeException e){
            log.error( "{}文件删除失败！失败原因{}", file.getAbsolutePath(),e);
        }
    }

    /**
     * 压缩文件
     *
     * @author itxinfei（心飞为你飞）
     * @param srcFile 原文件夹
     * @param zipFile 压缩文件
     **/
    public static void toZip(File srcFile,File zipFile){
        ZipUtil.zip(srcFile.getAbsolutePath(),zipFile.getAbsolutePath());
    }

    /**
     * 文件名称验证
     *
     * @param fileName 文件名称
     * @return true 正常 false 非法
     */
    public static boolean isValidFilename(String fileName){
        return !FileNameUtil.containsInvalid(fileName);
    }


    /**
     * 如果已打成jar包，则返回jar包所在目录;如果未打成jar，则返回resources所在目录
     *
     * @author itxinfei（心飞为你飞）
     * @return 目录
     **/
    public static String getSysRootResourcePath() {
        // 项目所在的目录
        return getSysRootPath() + File.separator + "config";
    }

    /**
     * 如果已打成jar包，则返回jar包所在目录;如果未打成jar，则返回resources所在目录
     *
     * @author itxinfei（心飞为你飞）
     * @return 目录
     **/
    public static String getSysRootPath() {
        // 项目的编译文件的根目录
        String path;
        try {
            path = URLDecoder.decode(FileUtil.class.getResource(StringPool.SLASH).getPath(), String.valueOf(StandardCharsets.UTF_8));
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }
        // 统一取出归档文件（jar/war）的绝对路径，再在下方取父目录；
        // 三种来源：
        //   Spring Boot 4 fat jar  nested:/D:/x/exec.jar/!BOOT-INF/classes!/
        //   旧版 fat jar         file:/D:/x/exec.jar!/BOOT-INF/classes/
        //   开发态               file:/D:/x/target/classes/
        String prefix = null;
        if (path.startsWith("nested:")) {
            prefix = "nested:";
            // 直接拿整段当文件路径会写出 "nested:\...\exec.jar/!config\download\x.xlsx"（2026-12-14 实测），
            // FileOutputStream 报「文件名、目录名或卷标语法不正确」
        } else if (path.startsWith("file:")) {
            prefix = "file:";
        }

        if (prefix != null) {
            String p = path.substring(prefix.length());
            int i = indexOfArchiveSeparator(p);
            if (i > 0) {
                // 归档内：返回 jar/war 所在目录（与开发态的 target/classes 同级，落盘可写）
                p = p.substring(0, i);
                p = stripLeadingSlashBeforeWindowsDrive(p);
                return new File(p).getParentFile().getAbsolutePath();
            }
            // 开发态（target/classes）
            p = stripLeadingSlashBeforeWindowsDrive(p);
            return new File(p).getAbsolutePath();
        }
        // 项目所在的目录
        return new File(path).getAbsolutePath();
    }

    /**
     * 返回归档内部分隔符（.jar/! 或 .jar!，war 同理）的起始下标，找不到返回 -1
     */
    private static int indexOfArchiveSeparator(String path) {
        for (String suffix : new String[]{".jar/!", ".jar!", ".war/!", ".war!"}) {
            int i = path.indexOf(suffix);
            if (i > 0) {
                return i;
            }
        }
        return -1;
    }

    /**
     * URL 解码后 Windows 盘符路径形如 /D:/x，去掉前导斜杠再交给 File，避免被解析成 D:\D:\x
     */
    private static String stripLeadingSlashBeforeWindowsDrive(String path) {
        if (path != null && path.startsWith("/") && path.length() > 2
                && Character.isLetter(path.charAt(1)) && path.charAt(2) == ':') {
            return path.substring(1);
        }
        return path;
    }

    /**
     * 修改文件名称，检测目录下是否有同名，有则改名没有则返回
     *
     * @author itxinfei（心飞为你飞）
     * @param file 文件
     * @return 文件
     **/
    public static File rename(File file) {

        if (Fc.isNull(file)) {
            return null;
        }

        File parentDir = file.getParentFile();
        if (ArrayUtil.isEmpty(parentDir.listFiles((dir, name) -> Fc.equalsValue(name,file.getName())))){
            return file;
        }else {
            String fileNamePrefix = FileNameUtil.getPrefix(file);

            String num = StringUtil.subBetween(fileNamePrefix,StringPool.LEFT_BRACKET,StringPool.RIGHT_BRACKET,true);
            if (Fc.isBlank(num) || !NumberUtil.isInteger(num)){
                fileNamePrefix = fileNamePrefix + StringPool.LEFT_BRACKET + "0" + StringPool.RIGHT_BRACKET;
            }else {
                fileNamePrefix = StringUtil.replace(fileNamePrefix,StringPool.LEFT_BRACKET + num + StringPool.RIGHT_BRACKET,StringPool.LEFT_BRACKET + Fc.toStr(NumberUtil.add(num,"1")) + StringPool.RIGHT_BRACKET);
            }

            return rename(new File(parentDir.getAbsolutePath() + File.separator + fileNamePrefix + StringPool.DOT + FileNameUtil.getSuffix(file)));
        }
    }

    /**
     * 保存上传文件
     *
     * @author itxinfei（心飞为你飞）
     * @param file 上传文件
     * @param savePath 保存路径
     * @return 文件路径
     **/
    public static File saveFile(MultipartFile file, String savePath) throws IOException{
        return saveFile(file,null,savePath);
    }

    /**
     * 保存上传文件
     *
     * @author itxinfei（心飞为你飞）
     * @param file 上传文件
     * @param fileSuffixName 支持得文件后缀
     * @param savePath 保存路径
     * @return 文件路径
     **/
    public static File saveFile(MultipartFile file,String fileSuffixName,String savePath) throws IOException {
        return saveFile(file, fileSuffixName, savePath,null);
    }

    /**
     * 保存上传文件
     *
     * @author itxinfei（心飞为你飞）
     * @param multipartFile 上传文件
     * @param fileSuffixName 支持得文件后缀
     * @param savePath 保存路径
     * @param fileName 文件名称
     * @return 文件路径
     **/
    public static File saveFile(MultipartFile multipartFile,String fileSuffixName,String savePath,String fileName) throws IOException {

        if (Fc.isBlank(fileName)){
            fileName = FileNameUtil.getPrefix(multipartFile.getOriginalFilename());
        }
        //获得文件后缀名
        String suffixName=FileNameUtil.getSuffix(multipartFile.getOriginalFilename());
        if (Fc.isNotBlank(fileSuffixName) && !StrUtil.containsIgnoreCase(fileSuffixName,suffixName) && !StrUtil.containsIgnoreCase(fileSuffixName, FileType.getFileType(multipartFile.getInputStream()))){
            throw new IllegalArgumentException("不支持的后缀类型");
        }

        File file = FileUtil.rename(new File(savePath+File.separator+DateUtil.today() + File.separator + fileName + "." + suffixName));

        assert file != null;
        if(!file.getParentFile().exists()){
            //noinspection ResultOfMethodCallIgnored
            file.getParentFile().mkdirs();
        }

        multipartFile.transferTo(file);

        log.debug("文件保存成功，文件路径={}",file.getAbsolutePath());

        return new File(savePath + File.separator + DateUtil.today() + File.separator + file.getName());
    }

    /**
     * 保存文件
     *
     * @author itxinfei（心飞为你飞）
     * @param bytes 上传文件
     * @param savePath 保存路径
     * @param fileName 文件名称
     * @return 文件路径
     **/
    public static File saveFile(byte[] bytes,String fileName,String savePath){

        String dir = DateUtil.format(DateUtil.date(), DatePattern.PURE_DATE_PATTERN);

        File file = FileUtil.rename(new File(savePath+File.separator + dir + File.separator + fileName + StringPool.DOT + FileTypeUtil.getType(IoUtil.toStream(bytes))));

        assert file != null;
        if(!file.getParentFile().exists()){
            //noinspection ResultOfMethodCallIgnored
            file.getParentFile().mkdirs();
        }

        FileUtil.writeBytes(bytes, file);

        log.debug("文件保存成功，文件路径={}", file.getAbsolutePath());

        return file;
    }

    /**
     * 读取上传文件内容
     *
     * @author itxinfei（心飞为你飞）
     * @param multipartFile 上传文件
     * @param chares 编码
     * @return 文件内容
     **/
    @SneakyThrows(IOException.class)
    public static List<String> readContent(MultipartFile multipartFile, String chares){

        List<String> list = new ArrayList<>();

        @Cleanup Reader reader = new InputStreamReader(multipartFile.getInputStream(), chares);
        BufferedReader br = new BufferedReader( reader);
        String line;
        while ((line = br.readLine()) != null) {
            // 一次读入一行数据
            if(Fc.isNotBlank(line)){
                list.add(line);
            }
        }

        return list;
    }

    /**
     * 文件下载
     *
     * @author itxinfei（心飞为你飞）
     * @param bytes byte内容
     * @param response HttpServletResponse
     * @param fileName 下载后的文件名
     * @return 是否下载成功
     **/
    public static Boolean download(byte[] bytes, HttpServletResponse response, String fileName) throws UnsupportedEncodingException {
        if (Fc.isNotEmpty(bytes)){
            // 设置 header 和 contentType
            final String contentType = ObjectUtil.defaultIfNull(cn.hutool.core.io.FileUtil.getMimeType(fileName), "application/octet-stream");
            // 针对 video/audio 的特殊处理：声明支持分段，但不截断长度（原先 -1 会导致实下字节数少于真实文件）
            if (StrUtil.containsAnyIgnoreCase(contentType, "video", "audio")) {
                response.setHeader("Content-Length", String.valueOf(bytes.length));
                response.setHeader("Accept-Ranges", "bytes");
            }
            // 输出附件
            JakartaServletUtil.write(response,  new ByteArrayInputStream(bytes), contentType, fileName);
            return true;
        }
        return false;
    }

    /**
     * 文件下载
     *
     * @author itxinfei（心飞为你飞）
     * @param file 文件
     * @param response HttpServletResponse
     * @param fileName 下载后的文件名
     * @return 是否下载成功
     **/
    public static boolean download(File file, HttpServletResponse response,String fileName) throws IOException {
        if (fileName != null) {
            // 如果文件存在，则进行下载
            if (file.exists()) {
                final String contentType = ObjectUtil.defaultIfNull(cn.hutool.core.io.FileUtil.getMimeType(fileName), "application/octet-stream");
                // 针对 video/audio 的特殊处理：声明支持分段，但不截断长度（原先 -1 会导致实下字节数少于真实文件）
                if (StrUtil.containsAnyIgnoreCase(contentType, "video", "audio")) {
                    response.setHeader("Content-Length", String.valueOf(file.length()));
                    response.setHeader("Accept-Ranges", "bytes");
                }
                JakartaServletUtil.write(response, getInputStream(file), contentType, fileName);
                return true;
            }
        }
        return false;
    }

    /**
     * 文件下载
     *
     * @author itxinfei（心飞为你飞）
     * @param inputStream 流
     * @param response HttpServletResponse
     * @param fileName 下载后的文件名
     * @return 是否下载成功
     **/
    public static boolean download(InputStream inputStream, HttpServletResponse response,String fileName) throws IOException {
        return download(inputStream, -1L, response, fileName);
    }

    /**
     * 文件下载
     *
     * @author itxinfei（心飞为你飞）
     * @param inputStream 流
     * @param contentLength 文件真实长度；未知时传 -1（不预设 Content-Length，由容器按实际写出决定）
     * @param response HttpServletResponse
     * @param fileName 下载后的文件名
     * @return 是否下载成功
     **/
    public static boolean download(InputStream inputStream, long contentLength, HttpServletResponse response,String fileName) throws IOException {
        if (fileName != null) {
            // 如果文件存在，则进行下载
            if (Fc.isNotEmpty(inputStream)) {
                final String contentType = ObjectUtil.defaultIfNull(cn.hutool.core.io.FileUtil.getMimeType(fileName), "application/octet-stream");

                // 针对 video/audio 的特殊处理：声明支持分段，但不截断长度（原先 available()-1 会按缓冲块大小截断流）
                if (StrUtil.containsAnyIgnoreCase(contentType, "video", "audio")) {
                    if (contentLength > 0) {
                        response.setHeader("Content-Length", String.valueOf(contentLength));
                    }
                    response.setHeader("Accept-Ranges", "bytes");
                }

                JakartaServletUtil.write(response, inputStream, contentType, fileName);
                return true;
            }
        }
        return false;
    }

}
