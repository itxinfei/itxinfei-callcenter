package com.qidiangk.xfhj.aster.service.impl;

import cn.hutool.core.date.DateUtil;
import com.qidiangk.xfhj.aster.constants.CallHangStateEnum;
import com.qidiangk.xfhj.aster.constants.CallStateEnum;
import com.qidiangk.xfhj.aster.constants.CallTypeEnum;
import com.qidiangk.xfhj.aster.constants.VariableNameEnum;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.CallInfoDao;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import top.jpower.core.asterisk.agi.fastagi.support.AgiSupport;
import top.jpower.core.util.utils.Fc;

import java.util.Date;

/**
 * 通话记录骨架：接通时落一条占位记录，挂断时补齐收尾字段。
 * <p>
 * 只做 AI 实时通话这一条链路的最小可用记录，字段口径与 {@code call_info} 现有历史数据一致：
 * <ul>
 *   <li>{@code linked_id} 存 Asterisk uniqueid，详情/录音/质检都按它回查；</li>
 *   <li>{@code file_id} 先写 MixMonitor 的录音标识，录音回传后由
 *       {@link CallInfoServiceImpl#saveFile(Long, String)} 按该标识换成真实文件ID。</li>
 * </ul>
 * 落库失败只告警，绝不让通话因为写记录而中断。
 *
 * @author mr.g
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CallRecordRecorder {

    /** 机器人侧结束通话时写入的挂断方标识，与历史数据口径一致 */
    private static final String HANGUP_BY_ROBOT = "robot";

    private final CallInfoDao callInfoDao;

    /**
     * 通话接通：落占位记录。
     *
     * @param support AGI 通道
     * @param ivrId   智能体ID（undefined 时允许为空）
     * @return 占位记录；落库失败返回 null，后续 finish 直接跳过
     */
    public CallInfoDO begin(AgiSupport support, Long ivrId) {
        try {
            Date now = DateUtil.date();
            CallInfoDO call = new CallInfoDO()
                    .setType(CallTypeEnum.valueOf(Fc.toInt(support.getCallType(), CallTypeEnum.IN.getValue())))
                    .setPhone(support.getPhone())
                    .setIvrId(ivrId)
                    .setLinkedId(support.getUniqueId())
                    .setChannelName(channelName(support))
                    .setChannelLine(channelLine(support))
                    .setState(CallStateEnum.ANSWER)
                    .setIsTransfer(Boolean.FALSE)
                    .setCallTime(now)
                    .setAnswerTime(now)
                    .setFileId(recordId(support));
            callInfoDao.save(call);
            log.info("[Cdr] 通话开始落库==>>uniqueid={}, phone={}, agent={}, recordId={}",
                    support.getUniqueId(), call.getPhone(), ivrId, call.getFileId());
            return call;
        } catch (Exception e) {
            log.warn("[Cdr] 通话开始记录落库失败，本次通话不写记录==>>uniqueid={}, error={}",
                    uniqueIdQuietly(support), e.getMessage(), e);
            return null;
        }
    }

    /**
     * 通话结束：补挂断时间、挂断状态与挂断方。
     *
     * @param call    {@link #begin} 返回的占位记录，可为 null
     * @param transfer 是否转人工
     * @param extension 转人工时的最后一个坐席分机，未转接传 null
     */
    public void finish(CallInfoDO call, boolean transfer, String extension) {
        if (call == null) {
            return;
        }
        try {
            call.setHangupTime(DateUtil.date())
                    .setState(CallStateEnum.HANG)
                    .setHangupState(CallHangStateEnum.NORMALLY)
                    .setHangupUser(HANGUP_BY_ROBOT)
                    .setIsTransfer(transfer);
            if (transfer && Fc.isNotBlank(extension)) {
                call.setExtension(extension);
            }
            callInfoDao.updateById(call);
            log.info("[Cdr] 通话结束落库==>>uniqueid={}, transfer={}, hangupTime={}",
                    call.getLinkedId(), transfer, call.getHangupTime());
        } catch (Exception e) {
            log.warn("[Cdr] 通话结束记录更新失败==>>linkedId={}, error={}",
                    call.getLinkedId(), e.getMessage(), e);
        }
    }

    /** 录音标识：AgiHandler 在挂记录时就写进通道变量，这里原样带进 file_id 占位 */
    private String recordId(AgiSupport support) {
        try {
            return support.getVariable(VariableNameEnum.RECORD_ID.getName());
        } catch (Exception e) {
            log.warn("[Cdr] 读取录音标识失败==>>{}", e.getMessage());
            return null;
        }
    }

    /** 中继线路：通道变量没有就留空，列表按空值展示「未知」 */
    private String channelLine(AgiSupport support) {
        try {
            return support.getVariable("CHANNEL_LINE");
        } catch (Exception e) {
            return null;
        }
    }

    private String channelName(AgiSupport support) {
        try {
            return support.channel() == null ? null : support.channel().getName();
        } catch (Exception e) {
            return null;
        }
    }

    private String uniqueIdQuietly(AgiSupport support) {
        try {
            return support.getUniqueId();
        } catch (Exception e) {
            return null;
        }
    }
}
