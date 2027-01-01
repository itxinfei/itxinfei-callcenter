package com.itxinfei.callcenter.aster.service.line.sip;

import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.service.line.LineProvider;
import com.itxinfei.callcenter.aster.service.line.LineTestMode;
import com.itxinfei.callcenter.aster.service.line.model.LineDeprovisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProvisionResult;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderCapabilities;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderContext;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderDescriptor;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderStatus;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestCommand;
import com.itxinfei.callcenter.aster.service.line.model.LineProviderTestResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 现有 SIP 中继的适配层。
 * <p>
 * 只读取 {@code call_trunk} 和 {@code ps_endpoints}，不改写现有中继配置。真实中继仍由
 * {@code TrunkProvisioner} 下发到 Asterisk，避免出现两套开通逻辑互相覆盖。
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
@RequiredArgsConstructor
public class SipTrunkLineProvider implements LineProvider {

    private static final String CODE = "sip-trunk";
    private static final String NAME = "SIP 中继（Asterisk 直连）";

    private final CallTrunkDao callTrunkDao;
    private final EndpointsDao endpointsDao;

    @Override
    public LineProviderDescriptor descriptor() {
        return LineProviderDescriptor.builder()
                .code(CODE)
                .name(NAME)
                .description("读取现有 call_trunk 配置，检查端点是否下发；开通仍走 /trunk 管理")
                .testMode(false)
                .implemented(true)
                .capabilities(LineProviderCapabilities.builder()
                        .protocols(List.of("sip"))
                        .inbound(true)
                        .outbound(true)
                        .did(true)
                        .numberProvisioning(false)
                        .numberRelease(false)
                        .realtimeStatus(false)
                        .cdr(true)
                        .recording(true)
                        .usage(false)
                        .build())
                .build();
    }

    @Override
    public LineProviderStatus status(LineProviderContext context) {
        Map<String, Object> details = new LinkedHashMap<>();
        try {
            List<CallTrunkDO> trunks = loadTrunks(context);
            int synced = 0;
            for (CallTrunkDO trunk : trunks) {
                if (endpointExists(trunk)) {
                    synced++;
                }
            }
            boolean configured = !trunks.isEmpty();
            boolean healthy = configured && synced == trunks.size()
                    && trunks.stream().allMatch(trunk -> Boolean.TRUE.equals(trunk.getEnabled()));
            details.put("checkedTrunks", trunks.size());
            details.put("syncedEndpoints", synced);
            details.put("registrationVerified", false);
            details.put("note", "这里只验证本地中继配置和 ps_endpoints，不验证运营商注册状态");
            String message;
            if (!configured) {
                message = "未找到可用的 SIP 中继";
            } else if (healthy) {
                message = "SIP 中继配置存在，端点已写入 Asterisk；运营商注册状态仍需线路商确认";
            } else {
                message = "存在未启用或未同步到 Asterisk 的 SIP 中继";
            }
            return LineProviderStatus.builder()
                    .provider(CODE)
                    .providerName(NAME)
                    .configured(configured)
                    .healthy(healthy)
                    .message(message)
                    .checkedAt(LocalDateTime.now())
                    .latencyMs(0L)
                    .details(details)
                    .build();
        } catch (RuntimeException exception) {
            details.put("error", exception.getClass().getSimpleName());
            return LineProviderStatus.builder()
                    .provider(CODE)
                    .providerName(NAME)
                    .configured(false)
                    .healthy(false)
                    .message("读取中继或 Asterisk 实时库失败")
                    .checkedAt(LocalDateTime.now())
                    .latencyMs(0L)
                    .details(details)
                    .build();
        }
    }

    @Override
    public LineProviderTestResult test(LineProviderTestCommand command) {
        String mode = LineTestMode.normalize(command == null ? null : command.getMode());
        if (!LineTestMode.supports(mode)) {
            return LineProviderTestResult.failure(CODE, mode, LineTestMode.UNSUPPORTED_MESSAGE);
        }
        if (command == null || command.getTrunkId() == null) {
            return LineProviderTestResult.failure(CODE, mode, "SIP 中继测试必须指定 trunkId");
        }
        CallTrunkDO trunk = callTrunkDao.getById(command.getTrunkId());
        if (trunk == null) {
            return LineProviderTestResult.failure(CODE, mode, "中继不存在: " + command.getTrunkId());
        }
        if (!Boolean.TRUE.equals(trunk.getEnabled())) {
            return LineProviderTestResult.failure(CODE, mode, "中继未启用: " + command.getTrunkId());
        }
        boolean endpointReady;
        try {
            endpointReady = endpointExists(trunk);
        } catch (RuntimeException exception) {
            return LineProviderTestResult.failure(CODE, mode,
                    "读取 Asterisk 实时库失败: " + exception.getClass().getSimpleName());
        }
        if (!endpointReady) {
            return LineProviderTestResult.failure(CODE, mode,
                    "Asterisk 端点未下发: " + trunk.getEndpoint());
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("trunkId", trunk.getId());
        details.put("endpoint", trunk.getEndpoint());
        details.put("connectType", trunk.getConnectType() == null ? null : trunk.getConnectType().name());
        details.put("host", trunk.getHost());
        details.put("port", trunk.getPort());
        details.put("lineNumber", trunk.getLineNumber());
        details.put("registrationVerified", false);
        return LineProviderTestResult.simulatedSuccess(CODE, mode, 0L,
                "中继配置检查通过；未发起真实呼叫，运营商注册状态需线路商确认", details);
    }

    @Override
    public LineProvisionResult provision(LineProvisionCommand command) {
        return LineProvisionResult.unsupported(CODE,
                "SIP 中继请通过 /trunk 新增和同步，provider 不重复写入 ps_endpoints");
    }

    @Override
    public LineProvisionResult deprovision(LineDeprovisionCommand command) {
        return LineProvisionResult.unsupported(CODE,
                "SIP 中继请通过 /trunk 删除，provider 不重复回收 Asterisk 端点");
    }

    private List<CallTrunkDO> loadTrunks(LineProviderContext context) {
        if (context != null && context.getTrunkId() != null) {
            CallTrunkDO trunk = callTrunkDao.getById(context.getTrunkId());
            return trunk == null ? List.of() : List.of(trunk);
        }
        return callTrunkDao.listEnabled();
    }

    private boolean endpointExists(CallTrunkDO trunk) {
        return trunk != null && trunk.getId() != null && endpointsDao.existEndpoint(trunk.getEndpoint());
    }
}
