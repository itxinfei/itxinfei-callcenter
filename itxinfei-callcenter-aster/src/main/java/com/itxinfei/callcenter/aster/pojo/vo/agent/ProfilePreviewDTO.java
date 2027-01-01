package com.itxinfei.callcenter.aster.pojo.vo.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 画像模版渲染预览入参
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "画像模版渲染预览入参")
public class ProfilePreviewDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "样例变量值，键为占位符里的变量名，如 \"107261456129000138.姓名\": \"张三\"、\"phone\": \"13800000000\"")
    private Map<String, Object> variables;
}
