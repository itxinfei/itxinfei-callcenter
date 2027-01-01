package com.itxinfei.callcenter.aster.service.line;

import com.itxinfei.callcenter.aster.service.line.model.LineDeprovisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineNumberCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineNumberInfo;
import com.itxinfei.callcenter.aster.service.line.model.LineNumberResult;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionResult;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderContext;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderDescriptor;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderStatus;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestResult;
import com.itxinfei.callcenter.aster.service.line.model.LineUsageCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineUsageResult;

import java.util.List;

/**
 * 线路供应商适配器 SPI。
 * <p>
 * 这一层只负责“线路供应”的差异：配置校验、状态、测试、开通、回收。呼叫控制、IVR、队列、
 * CDR 仍由 Asterisk 和现有业务层负责，不能把供应商 SDK 直接塞进呼叫链路。
 * <p>
 * 默认实现是 {@code mock}，不产生真实通话；{@code sip-trunk} 只做现有中继的适配和体检；
 * 运营商 HTTP API 用 {@code api} 占位，等真实合同和接口文档到位后再实现。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface LineProvider {

    /**
     * 供应商静态描述，不能依赖外部网络或数据库。
     */
    LineProviderDescriptor descriptor();

    /**
     * 查询当前状态。实现方必须保证不泄露密码、密钥、完整认证串。
     */
    LineProviderStatus status(LineProviderContext context);

    /**
     * 测试线路。默认只允许干跑，不能因为点了一次“测试”就给客户真实外呼。
     */
    LineProviderTestResult test(LineProviderTestCommand command);

    /**
     * 开通线路。默认不支持；需要真实开通的供应商自行覆盖，并保证幂等。
     */
    default LineProvisionResult provision(LineProvisionCommand command) {
        return LineProvisionResult.unsupported(descriptor().getCode(),
                "该线路供应商未实现开通接口，当前只保留契约位置");
    }

    /**
     * 回收线路。默认不支持；真实回收必须先查引用，避免把仍在用的线路释放掉。
     */
    default LineProvisionResult deprovision(LineDeprovisionCommand command) {
        return LineProvisionResult.unsupported(descriptor().getCode(),
                "该线路供应商未实现回收接口，当前只保留契约位置");
    }

    /**
     * 查询供应商可开号码。默认返回空列表；真实适配器必须把“可开”和“已占用”分开。
     */
    default List<LineNumberInfo> listNumbers(LineProviderContext context) {
        return List.of();
    }

    /**
     * 预留号码。默认不支持；真实预留必须幂等，并在成功后返回供应商引用ID。
     */
    default LineNumberResult reserveNumber(LineNumberCommand command) {
        return LineNumberResult.unsupported(descriptor().getCode(),
                "该线路供应商未实现号码预留接口，当前只保留契约位置");
    }

    /**
     * 释放号码。默认不支持；真实释放前必须先确认本地 DID、路由、外呼任务已解除引用。
     */
    default LineNumberResult releaseNumber(LineNumberCommand command) {
        return LineNumberResult.unsupported(descriptor().getCode(),
                "该线路供应商未实现号码释放接口，当前只保留契约位置");
    }

    /**
     * 查询用量/话单汇总。默认不支持；真实实现必须按时间范围拉取，不能一次拉全量话单。
     */
    default LineUsageResult usage(LineUsageCommand command) {
        return LineUsageResult.unsupported(descriptor().getCode(),
                "该线路供应商未实现用量查询接口，当前只保留契约位置");
    }
}
