package com.qidiangk.smart.aster.pojo.vo.cdr;

import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallTransferInfoDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 通话记录详情，附带对话内容与转接链路
 *
 * @author 心飞
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CdrDetailVO extends CallInfoDO {

    @Schema(description = "对话明细，按时间正序")
    private List<CallInfoDetailDO> messages;

    @Schema(description = "转接链路，按开始时间正序")
    private List<CallTransferInfoDO> transfers;
}
