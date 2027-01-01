package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallDidDao;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallDidDO;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 入站租户判定：先确认呼入端点租户，再确认 DID 全局归属、中继归属和绑定路由。
 * <p>
 * 判定顺序：通道变量 {@code ITXINFEI_CALLCENTER_TENANT} → 中继端点 {@code tenantid} → {@code call_did}。
 * 三者不能互相冲突；冲突直接拒绝，不猜租户。
 * 非默认租户没有配置 DID 时也拒绝，避免仅凭号码正则落进错误租户；默认租户保留历史路由兼容。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InboundDidGuard {

    private static final String DEFAULT_TENANT = "000000";
    private static final String TENANT_VARIABLE = "ITXINFEI_CALLCENTER_TENANT";

    private final CallDidDao callDidDao;
    private final CallTrunkDao callTrunkDao;
    private final CallRouteDao callRouteDao;
    private final ScheduleMatcher scheduleMatcher;

    /**
     * @param allowed  是否允许继续呼叫
     * @param reason   稳定原因码，写入日志和 ITXINFEI_CALLCENTER_DID_RESULT
     * @param tenant   最终使用的租户编码
     * @param did      命中的 DID，默认租户历史兼容时为 null
     * @param route    DID 绑定的呼入路由，未绑定或历史兼容时为 null
     */
    public record Result(boolean allowed, String reason, String tenant, CallDidDO did, CallRouteDO route) {

        public static Result allow(String reason, String tenant, CallDidDO did, CallRouteDO route) {
            return new Result(true, reason, tenant, did, route);
        }

        public static Result reject(String reason, String tenant, CallDidDO did) {
            return new Result(false, reason, tenant, did, null);
        }
    }

    public Result resolve(String phone, String endpointId, String endpointTenant, String channelTenant) {
        String currentTenant = Fc.isBlank(channelTenant) ? trim(endpointTenant) : channelTenant.trim();
        if (Fc.isBlank(currentTenant)) {
            return Result.reject("TENANT_MISSING", null, null);
        }
        if (Fc.isNotBlank(channelTenant) && !Objects.equals(channelTenant.trim(), trim(endpointTenant))) {
            log.warn("入站租户冲突：通道变量={}, 端点租户={}, endpoint={}",
                    channelTenant, endpointTenant, endpointId);
            return Result.reject("TENANT_VARIABLE_MISMATCH", currentTenant, null);
        }
        if (Fc.isBlank(phone)) {
            return Result.reject("DID_MISSING", currentTenant, null);
        }

        CallDidDO did = callDidDao.getByPhoneGlobal(phone.trim());
        if (did == null) {
            if (DEFAULT_TENANT.equals(currentTenant)) {
                return Result.allow("DID_NOT_CONFIGURED_LEGACY", currentTenant, null, null);
            }
            log.warn("非默认租户入站未配置 DID：tenant={}, phone={}, endpoint={}", currentTenant, PhoneMasker.mask(phone), endpointId);
            return Result.reject("DID_NOT_CONFIGURED", currentTenant, null);
        }
        if (!Objects.equals(did.getTenantCode(), currentTenant)) {
            // 2026-12-31 拍板确认（docs/64 §91.2）：当前前提下本分支基本不可达——
            // 端点查询带 MyBatis 租户过滤，跨租户 endpointId 先返回 ENDPOINT_NOT_FOUND；
            // DID 号码在新增/编辑时全局判重（CallDidDao#existsPhoneGlobal），同号跨租户属异常数据。
            // 保留该判定作最后防线：一旦历史脏数据或直连改库造成同号跨租户，入站按拒绝处理而非静默放行。
            log.warn("DID 租户冲突：did={}, didTenant={}, endpointTenant={}, endpoint={}",
                    PhoneMasker.mask(phone), did.getTenantCode(), currentTenant, endpointId);
            return Result.reject("DID_TENANT_MISMATCH", currentTenant, did);
        }
        if (Boolean.FALSE.equals(did.getEnabled())) {
            return Result.reject("DID_DISABLED", currentTenant, did);
        }

        if (!Fc.isNull(did.getTrunkId())) {
            String expectedEndpoint = TrunkEndpoint.of(did.getTrunkId());
            if (!Objects.equals(expectedEndpoint, endpointId)) {
                log.warn("DID 中继冲突：did={}, trunkId={}, expected={}, actual={}",
                        phone, did.getTrunkId(), expectedEndpoint, endpointId);
                return Result.reject("DID_TRUNK_MISMATCH", currentTenant, did);
            }
            CallTrunkDO trunk = callTrunkDao.getById(did.getTrunkId());
            if (trunk == null || Boolean.FALSE.equals(trunk.getEnabled())
                    || Fc.isNull(trunk.getTrunkType()) || !trunk.getTrunkType().canInbound()) {
                return Result.reject("DID_TRUNK_UNAVAILABLE", currentTenant, did);
            }
        }

        if (Fc.isNull(did.getRouteId())) {
            return Result.allow("DID_OK_ROUTE_BY_NUMBER", currentTenant, did, null);
        }
        CallRouteDO route = callRouteDao.getById(did.getRouteId());
        if (route == null) {
            return Result.reject("DID_ROUTE_NOT_FOUND", currentTenant, did);
        }
        if (Boolean.FALSE.equals(route.getEnabled())) {
            return Result.reject("DID_ROUTE_DISABLED", currentTenant, did);
        }
        if (!Objects.equals(route.getType(), CallRouteDirectionEnum.INBOUND)) {
            return Result.reject("DID_ROUTE_NOT_INBOUND", currentTenant, did);
        }
        if (!scheduleMatcher.isActive(route.getScheduleId(), LocalDateTime.now())) {
            return Result.reject("DID_ROUTE_SCHEDULE_INACTIVE", currentTenant, did);
        }
        return Result.allow("DID_OK", currentTenant, did, route);
    }

    private String trim(String value) {
        return Fc.isBlank(value) ? null : value.trim();
    }
}
