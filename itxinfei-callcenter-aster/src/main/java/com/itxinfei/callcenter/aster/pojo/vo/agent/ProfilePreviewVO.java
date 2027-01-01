package com.itxinfei.callcenter.aster.pojo.vo.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 画像模版渲染预览结果
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "画像模版渲染预览结果")
public class ProfilePreviewVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "原始模版正文")
    private String template;

    @Schema(description = "按样例变量渲染后的正文")
    private String rendered;

    @Schema(description = "模版里引用到的占位符")
    private List<String> placeholders;

    @Schema(description = "没有提供样例值、按运行期口径渲染为「无」的占位符")
    private List<String> unresolved;

    @Schema(description = "姓名占位符")
    private String namePlaceholder;

    @Schema(description = "按样例变量取到的姓名值；取不到为空")
    private String nameValue;
}
