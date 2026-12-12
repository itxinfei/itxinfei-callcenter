package com.itxinfei.callcenter.resource.service.file;

import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.util.Fc;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

/**
 * 上传文件校验
 * <p>
 * 统一校验文件名、大小、扩展名与 MIME，避免脚本类文件落到存储后被再次访问时执行
 * </p>
 *
 * @author itxinfei-callcenter
 */
@Component
public class FileUploadChecker {

    /**
     * 单文件大小上限，与 spring.servlet.multipart.max-file-size 对齐
     */
    public static final long MAX_SIZE = 256L * 1024 * 1024;

    private static final int MAX_NAME_LENGTH = 255;

    /**
     * 脚本、可执行文件以及可被浏览器当作页面执行的扩展名
     */
    private static final Set<String> DENIED_EXTENSIONS = Set.of(
            "html", "htm", "xhtml", "svg", "jsp", "jspx", "jspf",
            "war", "jar", "exe", "dll", "msi", "bat", "cmd", "sh",
            "php", "phtml", "asp", "aspx", "cer", "htaccess", "py", "rb", "pl");

    /**
     * 危险 MIME：浏览器可能按内容嗅探后当页面或脚本执行
     */
    private static final Set<String> DENIED_CONTENT_TYPES = Set.of(
            "text/html", "application/xhtml+xml", "image/svg+xml",
            "application/javascript", "text/javascript", "application/x-javascript",
            "application/x-shockwave-flash");

    /**
     * 校验上传文件
     *
     * @param fileName    原始文件名，可为空（内部接口按字节上传时允许缺失）
     * @param size        文件字节数
     * @param contentType 客户端声明的 MIME，可为空
     */
    public void check(String fileName, long size, String contentType) {
        CallcenterAssert.isTrue(Fc.isNotBlank(fileName), CallcenterError.Arg, "文件名不可为空");
        CallcenterAssert.isTrue(fileName.length() <= MAX_NAME_LENGTH, CallcenterError.Arg, "文件名长度不可超过 255");
        CallcenterAssert.isTrue(!fileName.contains("/") && !fileName.contains("\\"), CallcenterError.Arg, "文件名不可包含路径分隔符");
        CallcenterAssert.isTrue(size > 0 && size <= MAX_SIZE, CallcenterError.Arg, "文件大小需在 1B ~ 256MB 之间");

        String extension = extensionOf(fileName);
        if (Fc.isNotBlank(extension)) {
            CallcenterAssert.isTrue(!DENIED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT)),
                    CallcenterError.Arg, "不支持的文件类型:" + extension);
        }

        if (Fc.isNotBlank(contentType)) {
            String mime = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            CallcenterAssert.isTrue(!DENIED_CONTENT_TYPES.contains(mime),
                    CallcenterError.Arg, "不支持的文件类型:" + mime);
        }
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 || dot == fileName.length() - 1 ? "" : fileName.substring(dot + 1);
    }
}
