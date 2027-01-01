package com.itxinfei.callcenter.aster.pojo.vo.cdr;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 录音内容：按通话记录取对象存储录音字节。
 *
 * <p>归属校验在服务端完成（{@code requireCall} 带租户过滤），前端只拿本通话的字节，
 * 不再直连文件服务、也不接触明文 fileId。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CdrRecordingContentVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 文件名，用于 Content-Disposition */
    private String name;

    /** MIME 类型，按文件后缀推断 */
    private String contentType;

    /** 音频字节 */
    private byte[] data;
}
