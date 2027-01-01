package com.itxinfei.callcenter.aster.pojo.vo.eval;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 服务评价设置出参。
 *
 * <p>DEC-17：{@code GET /service-eval/setting} 原来直接返回 {@code ServiceEvalSettingDO}，
 * 基类内部字段（租户、创建人、更新人、删除时间等）一并外泄；本 VO 只保留页面要用的字段。</p>
 *
 * <p>设置没有时间展示需求，前端契约里也没有 {@code createTime}，故不带。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "服务评价设置")
public class ServiceEvalSettingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "评价模式：1 五分制 2 两键制 3 关闭")
    private Integer mode;

    @Schema(description = "提示音文件，Asterisk 可见路径且不带扩展名；为空则不播报也不收键")
    private String promptFile;

    @Schema(description = "等按键秒数")
    private Integer keyTimeoutSeconds;

    @Schema(description = "未按键重播次数")
    private Integer repeatTimes;

    @Schema(description = "是否再收一段语音留言")
    private Boolean allowComment;

    @Schema(description = "低分自动建单：1 开 0 关，默认关")
    private Integer autoTicketOnLow;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
