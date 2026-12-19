package com.itxinfei.callcenter.aster.pojo.bo.model;

import com.itxinfei.callcenter.aster.dbs.entity.model.ModelDO;
import com.itxinfei.callcenter.common.validated.group.Validation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 修改模型
 *
 * @author itxinfei
 */
@Data
public class ModelBO extends ModelDO {

    @NotNull(groups = Validation.Update.class, message = "是否删除关联的音色 不能为空")
    @Schema(description = "是否删除关联的音色")
    private Boolean isRemoveVoice;

}
