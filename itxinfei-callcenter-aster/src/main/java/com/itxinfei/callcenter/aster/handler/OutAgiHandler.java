package com.itxinfei.callcenter.aster.handler;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import com.itxinfei.callcenter.aster.constants.VariableNameEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointsDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.handler.service.AgiSupportImpl;
import com.itxinfei.callcenter.aster.service.IProcessService;
import com.itxinfei.callcenter.aster.service.impl.CallRecordRecorder;
import com.itxinfei.callcenter.aster.service.support.AmdDetector;
import com.itxinfei.callcenter.aster.utils.AsteriskChannelName;
import com.itxinfei.callcenter.aster.utils.RecordUtil;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiException;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.agi.annotation.Agi;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.AgiAbstractScript;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskMediaProperties;
import com.itxinfei.callcenter.aster.internal.utils.AgiContext;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import com.itxinfei.callcenter.platform.util.Fc;

import static com.itxinfei.callcenter.aster.constants.ConstantUtil.ONLINE_AGENT;
import static com.itxinfei.callcenter.aster.constants.VariableNameEnum.LINE_ID;

/**
 * 分级外呼处理
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Agi(value = "callout.agi", support = AgiSupportImpl.class)
@Component
@RequiredArgsConstructor
public class OutAgiHandler extends AgiAbstractScript {

    /**
     * 没有可用外呼线路时给坐席放的提示音（Asterisk sounds 目录里的录音名，不带扩展名）。
     * 录音格式与其它提示音一致：8000Hz / 16bit / 单声道 wav，放进 Asterisk sounds 目录即可。
     */
    private static final String NO_OUTBOUND_LINE_PROMPT = "no-outbound-line";

    private final IProcessService processService;
    private final RedissonClient redissonClient;
    private final EndpointsDao endpointsDao;
    private final CallTrunkDao callTrunkDao;
    private final CallcenterProperties callcenterProperties;
    private final AsteriskMediaProperties mediaProperties;
    private final CallRecordRecorder callRecordRecorder;

    @Override
    public void hangup(AgiSupport agiSupport) {
    }

    @Override
    @SneakyThrows(AgiException.class)
    public void service(AgiSupport agiSupport) {

        AgiContext.cache(agiSupport.channel()).put("timestart", DateUtil.date());

        // 开始录音
        String mixMonitorId = agiSupport.mixMonitor(RecordUtil.getServerRecord());
        agiSupport.setVariable(VariableNameEnum.RECORD_ID.getName(), mixMonitorId);

        // 获取到线路ID
        String lineId = agiSupport.getVariable(LINE_ID.getName());
        EndpointsDO endpointsDO = Fc.isBlank(lineId) ? getLine(agiSupport) : endpointsDao.getById(lineId);

        // 外呼目标号：以当前 dialplan 执行号为准。
        // 走 AMI/CLI Originate 建出来的通道，DNID 是坐席端点号（如 3001），
        // AgiSupport.getPhone() 先取 DNID 会把客户号码换成坐席分机号，外呼直接打错人
        String target = targetOf(agiSupport);

        // 外呼通话记录：拨号前落一条响铃态，挂机后补齐接听时间与挂断原因；
        // 以前外呼完全不落库，通话记录/质检/报表都查不到，录音回传也没地方关联
        String seatExtension = AsteriskChannelName.endpointOf(agiSupport.channel().getName());
        CallInfoDO callRecord = callRecordRecorder.beginOutbound(agiSupport, target, seatExtension, endpointsDO);
        // AMD 结果：接通瞬间由 dialplan 宏回传落库，这里只拿挂断后的兜底值（通常为空）
        String amdStatus = null;
        try {
            if (endpointsDO != null) {

                String phone = StrUtil.concat(true, endpointsDO.getPrefix(), target);
                if (processService.isPhoneZero(target, endpointsDO)) {
                    phone = "0" + phone;
                }

                // 外呼号码设置
                log.info("外呼号码=={}, 处理后的号码: {}, 外呼显示号码=={}", PhoneMasker.mask(target), PhoneMasker.mask(phone), PhoneMasker.mask(endpointsDO.getCallerid()));

                // 实现外呼。M() 宏在被叫接通瞬间跑 AMD：Dial 阻塞到挂断才返回，
                // 等它返回再检测，对方问候语早放完了，结果必然是 NOTSURE（D-T56-04）
                agiSupport.setVariable(AmdDetector.AMD_LINKED_VARIABLE, agiSupport.getUniqueId());
                agiSupport.channel().dial("PJSIP/" + phone + "@" + endpointsDO.getId(),
                        Fc.toInt(endpointsDO.getWaitAnswerSeconds(), 60),
                        "gM(" + AmdDetector.AMD_MACRO + ")");
                // 结果由 dialplan 宏经 AMI UserEvent 回传并直接落库；这里只兜底未升级 dialplan 的场景
                amdStatus = conclusiveAmd(agiSupport);
            } else {
                // 没有可用外呼线路（中继全停用、签入选中的线路被删）时，坐席只听到静音挂断，
                // 分不清是线路问题还是系统坏了，先放一句提示音再挂断
                log.error("未找到线路ID: {}，坐席 {} 外呼没有可用线路，播放提示音后挂断", lineId, seatExtension);
                agiSupport.playback(NO_OUTBOUND_LINE_PROMPT);
            }
        } finally {
            callRecordRecorder.finishOutbound(callRecord, agiSupport, endpointsDO, amdStatus);
        }
    }

    /** 外呼目标号：从 AGI 通道取值后交给 {@link #outboundTarget} 判定，口径由单测钉住 */
    private String targetOf(AgiSupport agiSupport) {
        return outboundTarget(agiSupport.channel().getName(),
                agiSupport.request().getExtension(), agiSupport.getPhone());
    }

    /**
     * 外呼目标号解析（包级可见，字段口径由单测钉住）。
     * <p>取当前 dialplan 执行号（agi_extension）：坐席话机拨号时它就是客户号码；
     * 由 AMI/CLI Originate 建出来的坐席腿，dialplan 把坐席端点号当分机号传进来（如 3001），
     * 采信它会把被叫写成坐席自己的分机号。所以 extension 缺失、或正好等于本通道坐席端点时，
     * 不采信，改用 DNID（{@code dnis}）。</p>
     */
    static String outboundTarget(String channelName, String extension, String dnis) {
        String dialed = Fc.isBlank(extension) ? null : extension.trim();
        String seat = AsteriskChannelName.endpointOf(channelName);
        if (Fc.isNotBlank(dialed) && !isSelfDialed(seat, dialed)) {
            return dialed;
        }
        log.info("[OutAgi] 当前拨号号缺失或等于坐席自身端点，被叫改用 DNID==>>endpoint={}, dialed={}, dnis={}",
                seat, dialed, PhoneMasker.mask(dnis));
        return dnis;
    }

    /**
     * 坐席给自己拨号：AMI Originate 场景 dialplan 传下来的 exten 就是坐席端点号（3001 / 3001web），
     * 那不是客户号码。两种写法都认，避免只判一种漏掉另一半。
     */
    private static boolean isSelfDialed(String seat, String dialed) {
        if (Fc.isBlank(seat)) {
            return false;
        }
        String lower = seat.toLowerCase();
        String withoutWeb = lower.endsWith("web") ? lower.substring(0, lower.length() - 3) : lower;
        return dialed.equalsIgnoreCase(lower) || dialed.equalsIgnoreCase(withoutWeb);
    }

    /**
     * 挂断后的 AMD 兜底读取（老 dialplan 未挂 M() 宏时才会真正执行到）。
     * <p>只有 HUMAN/MACHINE/FAX 算有效结论；NOTSURE/UNKNOWN 说明这时已经听不到问候语了，
     * 写进库只会把「没检测出来」误记成检测结果。没接通、通道已挂断或线路商环境不支持该应用时
     * 一律吞掉当作「没检测过」，绝不因为检测失败影响通话本身。</p>
     */
    private String conclusiveAmd(AgiSupport agiSupport) {
        try {
            agiSupport.exec("AMD");
            String status = AmdDetector.normalize(agiSupport.getVariable("AMDSTATUS"));
            return AmdDetector.HUMAN.equals(status) || AmdDetector.isMachine(status) ? status : null;
        } catch (Exception exception) {
            log.warn("[OutAgi] AMD 兜底检测失败，本次按未检测处理==>>{}", exception.getMessage());
            return null;
        }
    }

    /**
     * 获取线路人工外呼时候的线路
     *
     * @param agiSupport
     * @return
     */
    private EndpointsDO getLine(AgiSupport agiSupport) {
        String attend = AsteriskChannelName.endpointOf(agiSupport.channel().getName());
        String selected = selectedLine(attend);
        // 坐席签入时选过线路，但中继可能已被停用或改成纯呼入：不能再往下用，落兜底
        String lineId = Fc.isBlank(selected) ? null : callTrunkDao.getCallableEndpoint(selected);
        if (Fc.isBlank(lineId)) {
            if (Fc.isNotBlank(selected)) {
                log.warn("[OutAgi] 坐席选中线路已停用或不可呼出=={}, {}，改走兜底线路", attend, selected);
            } else {
                log.info("未获取到当前坐席的选中线路=={}, {}", attend, selected);
            }
            lineId = processService.getLimit1Line();
            if (Fc.isBlank(lineId)) {
                log.error("[OutAgi] 没有可用的外呼线路（中继需启用且用途为呼出/双向）=={}", attend);
                return null;
            }
        }
        return endpointsDao.getById(lineId);
    }

    /**
     * 读取坐席签入时选中的线路。
     * <p>ONLINE_AGENT 是 Redisson 编码的哈希，里面一旦出现本服务编码不了的值
     * （人工用 redis-cli 写过、跨版本编码不同），反序列化会直接抛异常；
     * 这里不能让它把整通外呼带崩，读不到就当作没选线路，落兜底。</p>
     */
    private String selectedLine(String attend) {
        try {
            return Fc.toStr(redissonClient.getMap(ONLINE_AGENT).get(attend));
        } catch (Exception exception) {
            log.warn("[OutAgi] 读取坐席选中线路失败，改走兜底线路=={}, {}", attend, exception.getMessage());
            return null;
        }
    }
}
