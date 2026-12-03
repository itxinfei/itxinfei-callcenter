package com.itxinfei.xfhj.aster.pojo.vo.cdr;

import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallInfoProfileDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallInfoDO;

@Data
@EqualsAndHashCode(callSuper = true)
public class CallInfoVO extends CallInfoDO {

    @Schema(description = "用户画像姓名")
    private String userProfileName;

    @Schema(description = "IVR名称")
    private String ivrName;

    @Schema(description = "线路号码")
    private String channelCallId;

    @Schema(description = "用户画像信息")
    private CallInfoProfileDO callInfoProfile;

}
