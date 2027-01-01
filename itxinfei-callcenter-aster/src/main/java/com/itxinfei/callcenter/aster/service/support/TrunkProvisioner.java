package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.EndpointsAuthTypeEnum;
import com.itxinfei.callcenter.aster.constants.EndpointsDtmfModeEnum;
import com.itxinfei.callcenter.aster.constants.EndpointsTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkConnectTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.AorsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.AuthsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointIdIpDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AorsDO;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AuthsDO;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointIdIpDO;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointsDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 中继下发：把业务中继配置写到 Asterisk realtime 的四张表。
 * <p>
 * 端点 ID 固定为 {@code trunk_<业务ID>}，外呼拨号串是 {@code PJSIP/<号码>@trunk_<业务ID>}，
 * 与底座 {@code OutAgiHandler} 的拨号方式一致。PJSIP 走 realtime，写完即生效，无需 reload。
 * <p>
 * 每次同步采用「先清后建」：切换对接方式时不会残留旧的 auth / idip 记录。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TrunkProvisioner {

    private static final String DEFAULT_TENANT = "000000";
    private static final String DEFAULT_CODECS = "ulaw,alaw,g729,gsm";
    /**
     * 中继呼入进入的上下文，与底座 extensions.conf 的 inbound-dialer 对应
     */
    private static final String INBOUND_CONTEXT = "inbound-dialer";

    private final AorsDao aorsDao;
    private final AuthsDao authsDao;
    private final EndpointsDao endpointsDao;
    private final EndpointIdIpDao endpointIdIpDao;

    public String endpointId(Long trunkId) {
        CallcenterAssert.notNull(trunkId, CallcenterError.Business, "中继ID不能为空");
        return TrunkEndpoint.of(trunkId);
    }

    /**
     * 同步一条中继；停用则只回收端点
     */
    public void sync(CallTrunkDO trunk) {
        CallcenterAssert.notNull(trunk, CallcenterError.Business, "中继不存在");
        CallcenterAssert.notNull(trunk.getId(), CallcenterError.Business, "中继ID不能为空");
        String endpointId = endpointId(trunk.getId());
        removeEndpoint(endpointId);
        if (Boolean.FALSE.equals(trunk.getEnabled())) {
            log.info("中继已停用，端点已回收：{}", endpointId);
            return;
        }
        try {
            createAor(trunk, endpointId);
            if (TrunkConnectTypeEnum.AUTH.equals(trunk.getConnectType())) {
                createAuth(trunk, endpointId);
            } else {
                createIdIp(trunk, endpointId);
            }
            createEndpoint(trunk, endpointId);
            log.info("中继下发完成：trunk={}, endpoint={}", trunk.getId(), endpointId);
        } catch (RuntimeException exception) {
            // 外部库没有事务，失败时把本轮写过的记录清掉，避免半截配置
            removeEndpoint(endpointId);
            throw exception;
        }
    }

    /**
     * 删除中继对应的全部 realtime 配置
     */
    public void remove(Long trunkId) {
        if (Fc.isNull(trunkId)) {
            return;
        }
        removeEndpoint(endpointId(trunkId));
    }

    private void removeEndpoint(String endpointId) {
        endpointsDao.remove(Wrappers.getQueryWrapper().eq(EndpointsDO::getId, endpointId));
        endpointIdIpDao.remove(Wrappers.getQueryWrapper().eq(EndpointIdIpDO::getEndpoint, endpointId));
        authsDao.remove(Wrappers.getQueryWrapper().eq(AuthsDO::getId, endpointId));
        aorsDao.remove(Wrappers.getQueryWrapper().eq(AorsDO::getId, endpointId));
    }

    private void createAor(CallTrunkDO trunk, String endpointId) {
        String contact = contact(trunk);
        AorsDO aor = AorsDO.builder()
                .id(endpointId)
                .contact(contact)
                .maxContacts(resolveMaxContacts(trunk))
                .removeExisting(TrunkConnectTypeEnum.AUTH.equals(trunk.getConnectType()) ? "yes" : "no")
                .qualifyFrequency(60)
                .build();
        aorsDao.save(aor);
    }

    private void createAuth(CallTrunkDO trunk, String endpointId) {
        String username = trunk.getAuthUsername() == null ? null : trunk.getAuthUsername().trim();
        CallcenterAssert.notNull(username, CallcenterError.Business, "账号认证方式必须填写认证账号");
        CallcenterAssert.notNull(trunk.getAuthPassword(), CallcenterError.Business, "账号认证方式必须填写认证密码");
        AuthsDO auth = AuthsDO.builder()
                .id(endpointId)
                .authType(EndpointsAuthTypeEnum.USERPASS)
                .username(username)
                .password(trunk.getAuthPassword())
                .realm(realm(trunk))
                .build();
        authsDao.save(auth);
    }

    private void createIdIp(CallTrunkDO trunk, String endpointId) {
        EndpointIdIpDO idIp = EndpointIdIpDO.builder()
                .id(endpointId + "_ip")
                .endpoint(endpointId)
                .match(trunk.getHost().trim())
                .srvLookups(Boolean.FALSE)
                .build();
        endpointIdIpDao.save(idIp);
    }

    private void createEndpoint(CallTrunkDO trunk, String endpointId) {
        boolean auth = TrunkConnectTypeEnum.AUTH.equals(trunk.getConnectType());
        EndpointsDO endpoint = EndpointsDO.builder()
                .id(endpointId)
                .businessType(EndpointsTypeEnum.LINE.getName())
                .transport("transport-" + transport(trunk))
                .aors(endpointId)
                .auth(auth ? endpointId : null)
                .outboundAuth(auth ? endpointId : null)
                .context(INBOUND_CONTEXT)
                .disallow("all")
                .allow(DEFAULT_CODECS)
                .directMedia(Boolean.FALSE)
                .dtmfMode(EndpointsDtmfModeEnum.RFC4733)
                .identifyBy(auth ? "auth_username,username" : "ip")
                .callerid(Fc.isBlank(trunk.getLineNumber()) ? null : trunk.getLineNumber().trim())
                .fromUser(Fc.isBlank(trunk.getFromUser()) ? null : trunk.getFromUser().trim())
                .fromDomain(Fc.isBlank(trunk.getFromDomain()) ? null : trunk.getFromDomain().trim())
                .rewriteContact(Boolean.TRUE)
                .forceRport(Boolean.TRUE)
                .tenantid(Fc.isBlank(trunk.getTenantCode()) ? DEFAULT_TENANT : trunk.getTenantCode().trim())
                .waitAnswerSeconds(trunk.getWaitAnswerSeconds())
                .addZero(Boolean.TRUE.equals(trunk.getAddZero()))
                .prefix(Fc.isBlank(trunk.getPrefix()) ? null : trunk.getPrefix().trim())
                .build();
        endpointsDao.save(endpoint);
    }

    private String contact(CallTrunkDO trunk) {
        String host = trunk.getHost().trim();
        // CIDR 只用于呼入识别，不能作为外呼目标地址
        if (host.contains("/")) {
            return null;
        }
        return "sip:" + host + ":" + resolvePort(trunk);
    }

    private String realm(CallTrunkDO trunk) {
        if (Fc.isNotBlank(trunk.getFromDomain())) {
            return trunk.getFromDomain().trim();
        }
        String host = trunk.getHost().trim();
        return host.contains("/") ? host.substring(0, host.indexOf('/')) : host;
    }

    private int resolvePort(CallTrunkDO trunk) {
        return Fc.isNull(trunk.getPort()) ? 5060 : trunk.getPort();
    }

    private int resolveMaxContacts(CallTrunkDO trunk) {
        if (!TrunkConnectTypeEnum.AUTH.equals(trunk.getConnectType())) {
            return 1;
        }
        return Fc.isNull(trunk.getMaxContacts()) ? 1 : trunk.getMaxContacts();
    }

    private String transport(CallTrunkDO trunk) {
        String value = Fc.isBlank(trunk.getTransport()) ? "udp" : trunk.getTransport().trim().toLowerCase();
        return value;
    }
}
