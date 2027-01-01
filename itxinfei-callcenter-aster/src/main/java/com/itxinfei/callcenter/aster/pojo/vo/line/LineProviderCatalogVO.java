package com.itxinfei.callcenter.aster.pojo.vo.line;

import com.itxinfei.callcenter.aster.service.line.model.LineProviderDescriptor;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 线路供应商目录。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Schema(description = "线路供应商目录")
public class LineProviderCatalogVO {

    @Schema(description = "当前激活供应商标识")
    private String activeProvider;

    @Schema(description = "当前激活供应商是否为测试替身")
    private boolean testMode;

    @Schema(description = "已装配的供应商")
    private List<LineProviderDescriptor> providers;
}
