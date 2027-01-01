package com.itxinfei.callcenter.aster.service.support;

import com.mybatisflex.core.tenant.TenantManager;
import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.constants.EndpointsAuthTypeEnum;
import com.itxinfei.callcenter.aster.constants.EndpointsDtmfModeEnum;
import com.itxinfei.callcenter.aster.constants.EndpointsMediaEncryptionEnum;
import com.itxinfei.callcenter.aster.constants.EndpointsTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.AorsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.AuthsDao;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.EndpointsDao;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AorsDO;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AuthsDO;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointsDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ExtensionCredentialVO;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.util.Fc;

import java.security.SecureRandom;
import java.util.Objects;

/**
 * 分机开通：把业务坐席的分机号落到 Asterisk realtime 三张表。
 * <p>
 * PJSIP 走 realtime 查询，写完 `ps_aors` / `ps_auths` / `ps_endpoints` 后话机直接 REGISTER 即可，
 * 不需要 reload 配置文件；但要求 Asterisk 的 `sorcery.conf` / `extconfig.conf` 已指向这三张表。
 * <p>
 * 写入顺序为先 Asterisk 表、后业务表：Asterisk 表写失败时业务表还没动，事务回滚是干净的；
 * 反过来则可能留下「业务有分机、PBX 没有」的脏状态。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExtensionProvisioner {

    /**
     * 分机号落 SIP 用户名，只允许数字，避免出现 URI 特殊字符
     */
    private static final String DEFAULT_TRANSPORT = "transport-udp";
    /**
     * H5 软电话独立端点后缀，避免把物理话机端点改成 WebRTC 后话机媒体不通。
     */
    private static final String WEB_ENDPOINT_SUFFIX = "web";
    private static final String WEB_TRANSPORT = "transport-wss";
    private static final String WEB_CODECS = "ulaw,alaw,opus";
    /**
     * 坐席话机呼出时进入的上下文。内部互拨由 from-internal 按主叫端点做租户前缀解析，
     * 非分机号码仍回落到 outbound-dialer。
     */
    private static final String DEFAULT_CONTEXT = "from-internal";
    private static final String DEFAULT_CODECS = "ulaw,alaw,g729,gsm";
    private static final String DEFAULT_TENANT = "000000";
    /**
     * 去掉易混淆的 0/O、1/I/l，坐席要照着念给现场配置话机
     */
    private static final String PASSWORD_CHARS = "abcdefghjkmnpqrstuvwxyz23456789";
    private static final int PASSWORD_LENGTH = 12;

    private final SecureRandom random = new SecureRandom();

    private final AorsDao aorsDao;
    private final AuthsDao authsDao;
    private final EndpointsDao endpointsDao;
    private final PhysicalNameResolver physicalNameResolver;

    /**
     * 开通分机。已存在且类型为坐席的分机按「复用」处理：补齐缺失的 AOR/AUTH，不覆盖已有密码。
     *
     * @param extension   分机号
     * @param displayName 显示名，写 callerid 的可读部分
     * @param tenantCode  租户编码，写 ps_endpoints.tenantid
     * @return 注册凭据
     */
    public ExtensionCredentialVO provision(String extension, String displayName, String tenantCode) {
        String ext = normalize(extension);
        String tenant = physicalNameResolver.normalizeTenant(tenantCode);
        String endpointId = physicalNameResolver.endpointId(ext, tenant);
        String callerId = Fc.isBlank(displayName) ? ext : displayName.trim() + " <" + ext + ">";

        EndpointsDO endpoint = lookupEndpoint(endpointId);
        boolean reused = endpoint != null;
        if (reused) {
            CallcenterAssert.isTrue(EndpointsTypeEnum.ATTEND.getName().equals(endpoint.getBusinessType()),
                    CallcenterError.Business, "分机号已被线路占用：" + ext);
            CallcenterAssert.isTrue(Fc.isBlank(endpoint.getAors()) || endpointId.equals(endpoint.getAors()),
                    CallcenterError.Business, "分机号在 Asterisk 中的 AOR 配置不一致：" + endpointId);
            CallcenterAssert.isTrue(Objects.equals(resolveTenant(endpoint.getTenantid()), tenant),
                    CallcenterError.Business, "分机号已被其他租户占用：" + ext);
        }

        String password = ensureAuth(endpointId);
        ensureAor(endpointId);
        String tenantVariable = "TENANT_ID=" + tenant;
        if (!reused) {
            EndpointsDO created = EndpointsDO.builder()
                    .id(endpointId)
                    .businessType(EndpointsTypeEnum.ATTEND.getName())
                    .transport(DEFAULT_TRANSPORT)
                    .aors(endpointId)
                    .auth(endpointId)
                    .context(DEFAULT_CONTEXT)
                    .disallow("all")
                    .allow(DEFAULT_CODECS)
                    .directMedia(Boolean.FALSE)
                    .dtmfMode(EndpointsDtmfModeEnum.RFC4733)
                    .callerid(callerId)
                    .rewriteContact(Boolean.TRUE)
                    .forceRport(Boolean.TRUE)
                    .setVar(tenantVariable)
                    .tenantid(tenant)
                    .build();
            endpointsDao.save(created);
            log.info("分机开通完成：extension={}, endpoint={}, tenant={}", ext, endpointId, tenant);
        } else {
            // 复用端点时保留现场调过的传输/编码，只同步坐席显示名、内部互拨上下文和租户变量。
            // 用 UpdateWrapper 只写这几列，避免把其它未适配的枚举列一起回写。
            boolean contextChanged = !DEFAULT_CONTEXT.equals(endpoint.getContext());
            boolean callerIdChanged = !Objects.equals(endpoint.getCallerid(), callerId);
            boolean setVarChanged = !Objects.equals(endpoint.getSetVar(), tenantVariable);
            if (contextChanged || callerIdChanged || setVarChanged) {
                endpointsDao.update(UpdateWrapper.of(EndpointsDO.class)
                                .set(EndpointsDO::getContext, DEFAULT_CONTEXT)
                                .set(EndpointsDO::getCallerid, callerId)
                                .set(EndpointsDO::getSetVar, tenantVariable)
                                .toEntity(),
                        Wrappers.getQueryWrapper().eq(EndpointsDO::getId, endpointId));
            }
            log.info("复用已存在分机：extension={}, endpoint={}, context={}, tenantVar={}",
                    ext, endpointId, DEFAULT_CONTEXT, tenantVariable);
        }

        return buildCredential(ext, endpointId, password, reused);
    }

    /**
     * 开通 H5/WebRTC 端点。与 UDP 分机端点分离，物理话机仍走 transport-udp，
     * 浏览器走 transport-wss + DTLS-SRTP；两者共用同一个租户逻辑分机。
     *
     * @param extension   逻辑分机号
     * @param displayName 坐席显示名
     * @param tenantCode  租户编码
     * @return WebRTC 端点凭据
     */
    public ExtensionCredentialVO provisionWeb(String extension, String displayName, String tenantCode) {
        String ext = normalize(extension);
        String tenant = physicalNameResolver.normalizeTenant(tenantCode);
        String webEndpointId = webEndpointId(ext, tenant);
        String callerId = Fc.isBlank(displayName) ? ext : displayName.trim() + " <" + ext + ">";
        String tenantVariable = "TENANT_ID=" + tenant;

        String password = ensureAuth(webEndpointId);
        ensureAor(webEndpointId, 0);

        EndpointsDO existing = lookupEndpoint(webEndpointId);
        if (existing == null) {
            EndpointsDO created = EndpointsDO.builder()
                    .id(webEndpointId)
                    .businessType(EndpointsTypeEnum.ATTEND.getName())
                    .transport(WEB_TRANSPORT)
                    .aors(webEndpointId)
                    .auth(webEndpointId)
                    .context(DEFAULT_CONTEXT)
                    .disallow("all")
                    .allow(WEB_CODECS)
                    .directMedia(Boolean.FALSE)
                    .dtmfMode(EndpointsDtmfModeEnum.RFC4733)
                    .callerid(callerId)
                    .rewriteContact(Boolean.TRUE)
                    .forceRport(Boolean.TRUE)
                    .iceSupport(Boolean.TRUE)
                    .rtpSymmetric(Boolean.TRUE)
                    .mediaEncryption(EndpointsMediaEncryptionEnum.DTLS)
                    .mediaUseReceivedTransport("yes")
                    .dtlsAutoGenerateCert("yes")
                    .webrtc("yes")
                    .setVar(tenantVariable)
                    .tenantid(tenant)
                    .build();
            endpointsDao.save(created);
            log.info("WebRTC 分机开通完成：extension={}, endpoint={}, tenant={}", ext, webEndpointId, tenant);
        } else {
            CallcenterAssert.isTrue(EndpointsTypeEnum.ATTEND.getName().equals(existing.getBusinessType()),
                    CallcenterError.Business, "WebRTC 端点已被非坐席资源占用：" + webEndpointId);
            CallcenterAssert.isTrue(Objects.equals(resolveTenant(existing.getTenantid()), tenant),
                    CallcenterError.Business, "WebRTC 端点已被其他租户占用：" + webEndpointId);
            endpointsDao.update(UpdateWrapper.of(EndpointsDO.class)
                            .set(EndpointsDO::getTransport, WEB_TRANSPORT)
                            .set(EndpointsDO::getContext, DEFAULT_CONTEXT)
                            .set(EndpointsDO::getCallerid, callerId)
                            .set(EndpointsDO::getSetVar, tenantVariable)
                            .set(EndpointsDO::getWebrtc, "yes")
                            .set(EndpointsDO::getMediaEncryption, EndpointsMediaEncryptionEnum.DTLS)
                            .set(EndpointsDO::getIceSupport, Boolean.TRUE)
                            .set(EndpointsDO::getRtpSymmetric, Boolean.TRUE)
                            .set(EndpointsDO::getMediaUseReceivedTransport, "yes")
                            .set(EndpointsDO::getDtlsAutoGenerateCert, "yes")
                            .toEntity(),
                    Wrappers.getQueryWrapper().eq(EndpointsDO::getId, webEndpointId));
            log.info("WebRTC 分机已复用：extension={}, endpoint={}, tenant={}", ext, webEndpointId, tenant);
        }

        return buildCredential(ext, webEndpointId, password, false, WEB_TRANSPORT);
    }

    /**
     * 查询 H5/WebRTC 端点凭据。
     */
    public ExtensionCredentialVO getWebCredential(String extension, String tenantCode) {
        String ext = normalize(extension);
        String tenant = physicalNameResolver.normalizeTenant(tenantCode);
        String webEndpointId = webEndpointId(ext, tenant);
        EndpointsDO endpoint = lookupEndpoint(webEndpointId);
        assertTenant(endpoint, ext, tenant);
        AuthsDO auth = authsDao.getOne(Wrappers.getQueryWrapper().eq(AuthsDO::getId, webEndpointId));
        CallcenterAssert.notNull(auth, CallcenterError.Business, "WebRTC 分机缺少认证配置：" + ext);
        return buildCredential(ext, webEndpointId, auth.getPassword(), true, WEB_TRANSPORT);
    }

    /**
     * H5/WebRTC 端点的物理 ID，默认租户 {@code 1002web}，其他租户 {@code t000001_1002web}。
     */
    public String webEndpointId(String extension, String tenantCode) {
        String ext = normalize(extension);
        String tenant = physicalNameResolver.normalizeTenant(tenantCode);
        return physicalNameResolver.endpointId(ext, tenant) + WEB_ENDPOINT_SUFFIX;
    }

    /**
     * 重置分机密码：删掉原 AUTH 记录后按同 ID 重建，PJSIP realtime 下一次认证即生效。
     */
    public ExtensionCredentialVO resetPassword(String extension, String tenantCode) {
        String ext = normalize(extension);
        String tenant = physicalNameResolver.normalizeTenant(tenantCode);
        String endpointId = physicalNameResolver.endpointId(ext, tenant);
        EndpointsDO endpoint = lookupEndpoint(endpointId);
        assertTenant(endpoint, ext, tenant);
        removeAuth(endpointId);
        String password = ensureAuth(endpointId);
        log.info("分机密码已重置：extension={}, endpoint={}", ext, endpointId);
        return buildCredential(ext, endpointId, password, true);
    }

    /**
     * 查询分机凭据，供管理端展示给坐席
     */
    public ExtensionCredentialVO getCredential(String extension, String tenantCode) {
        String ext = normalize(extension);
        String tenant = physicalNameResolver.normalizeTenant(tenantCode);
        String endpointId = physicalNameResolver.endpointId(ext, tenant);
        EndpointsDO endpoint = lookupEndpoint(endpointId);
        assertTenant(endpoint, ext, tenant);
        AuthsDO auth = authsDao.getOne(Wrappers.getQueryWrapper().eq(AuthsDO::getId, endpointId));
        CallcenterAssert.notNull(auth, CallcenterError.Business, "分机缺少认证配置：" + ext);
        ExtensionCredentialVO vo = buildCredential(ext, endpointId, auth.getPassword(), true);
        if (Fc.isNotBlank(endpoint.getTransport())) {
            vo.setTransport(endpoint.getTransport());
        }
        if (Fc.isNotBlank(endpoint.getContext())) {
            vo.setContext(endpoint.getContext());
        }
        return vo;
    }

    /**
     * 回收分机：只删坐席类型端点，线路端点不动
     */
    public void deprovision(String extension, String tenantCode) {
        if (Fc.isBlank(extension)) {
            return;
        }
        String ext = normalize(extension);
        String tenant = physicalNameResolver.normalizeTenant(tenantCode);
        String endpointId = physicalNameResolver.endpointId(ext, tenant);
        EndpointsDO endpoint = lookupEndpoint(endpointId);
        if (Fc.isNull(endpoint)) {
            return;
        }
        if (!EndpointsTypeEnum.ATTEND.getName().equals(endpoint.getBusinessType())) {
            log.warn("分机号对应线路端点，跳过回收：extension={}, endpoint={}", ext, endpointId);
            return;
        }
        if (!Objects.equals(resolveTenant(endpoint.getTenantid()), tenant)) {
            log.warn("分机属于其他租户，跳过回收：extension={}, endpoint={}, tenant={}",
                    ext, endpointId, endpoint.getTenantid());
            return;
        }
        endpointsDao.remove(Wrappers.getQueryWrapper().eq(EndpointsDO::getId, endpointId));
        removeAuth(endpointId);
        aorsDao.remove(Wrappers.getQueryWrapper().eq(AorsDO::getId, endpointId));
        removeWebEndpoint(webEndpointId(ext, tenant), tenant);
        log.info("分机已回收：extension={}, endpoint={}", ext, endpointId);
    }

    private void removeWebEndpoint(String webEndpointId, String tenant) {
        EndpointsDO web = lookupEndpoint(webEndpointId);
        if (web == null || !Objects.equals(resolveTenant(web.getTenantid()), tenant)) {
            return;
        }
        endpointsDao.remove(Wrappers.getQueryWrapper().eq(EndpointsDO::getId, webEndpointId));
        removeAuth(webEndpointId);
        aorsDao.remove(Wrappers.getQueryWrapper().eq(AorsDO::getId, webEndpointId));
    }

    private void assertTenant(EndpointsDO endpoint, String extension, String tenantCode) {
        CallcenterAssert.notNull(endpoint, CallcenterError.Business, "Asterisk 中没有该分机：" + extension);
        CallcenterAssert.isTrue(Objects.equals(resolveTenant(endpoint.getTenantid()), resolveTenant(tenantCode)),
                CallcenterError.Business, "该分机不属于当前租户：" + extension);
    }

    private String resolveTenant(String tenantCode) {
        return Fc.isBlank(tenantCode) ? DEFAULT_TENANT : tenantCode.trim();
    }

    private String normalize(String extension) {
        CallcenterAssert.notEmpty(extension, CallcenterError.Business, "分机号不能为空");
        String ext = extension.trim();
        CallcenterAssert.isTrue(NumberRules.isExtension(ext), CallcenterError.Business,
                "分机号只能是 2-16 位数字：" + extension);
        return ext;
    }

    private EndpointsDO lookupEndpoint(String extension) {
        return TenantManager.withoutTenantCondition(() -> endpointsDao.getOne(
                Wrappers.getQueryWrapper().eq(EndpointsDO::getId, extension)));
    }

    private void ensureAor(String extension) {
        ensureAor(extension, 60);
    }

    private void ensureAor(String extension, int qualifyFrequency) {
        AorsDO existing = aorsDao.getById(extension);
        if (existing != null) {
            // 存量分机可能还是 remove_existing=0：话机换 IP/端口重注册时会被 403。
            // 坐席 AOR 固定单联系人，补成 yes 后才能让新 Contact 顶掉旧 Contact。
            if (!"yes".equalsIgnoreCase(existing.getRemoveExisting())) {
                // 只更新 remove_existing，避免 updateById 连带把 remove_unavailable 等枚举列
                // 用 Boolean/空值回写，触发 "Data truncated for column"。
                aorsDao.update(UpdateWrapper.of(AorsDO.class)
                                .set(AorsDO::getRemoveExisting, "yes")
                                .toEntity(),
                        Wrappers.getQueryWrapper().eq(AorsDO::getId, extension));
                log.info("分机 AOR 已改为允许替换联系人：endpoint={}", extension);
            }
            if (!Objects.equals(existing.getQualifyFrequency(), qualifyFrequency)) {
                aorsDao.update(UpdateWrapper.of(AorsDO.class)
                                .set(AorsDO::getQualifyFrequency, qualifyFrequency)
                                .toEntity(),
                        Wrappers.getQueryWrapper().eq(AorsDO::getId, extension));
                log.info("分机 AOR 探测频率已调整：endpoint={}, qualify={}", extension, qualifyFrequency);
            }
            return;
        }
        AorsDO aor = AorsDO.builder()
                .id(extension)
                .maxContacts(1)
                .removeExisting("yes")
                .qualifyFrequency(qualifyFrequency)
                .build();
        aorsDao.save(aor);
    }

    /**
     * 保证 AUTH 存在；已存在则沿用原密码，避免每次编辑坐席都改密码导致话机掉线
     */
    private String ensureAuth(String extension) {
        AuthsDO auth = authsDao.getOne(Wrappers.getQueryWrapper().eq(AuthsDO::getId, extension));
        if (auth != null && Fc.isNotBlank(auth.getPassword())) {
            return auth.getPassword();
        }
        if (auth != null) {
            // 密码为空的半截记录没有保留价值，按同 ID 重建
            removeAuth(extension);
        }
        String password = generatePassword();
        AuthsDO created = AuthsDO.builder()
                .id(extension)
                .authType(EndpointsAuthTypeEnum.USERPASS)
                .username(extension)
                .password(password)
                .build();
        authsDao.save(created);
        return password;
    }

    private void removeAuth(String extension) {
        authsDao.remove(Wrappers.getQueryWrapper().eq(AuthsDO::getId, extension));
    }

    private String generatePassword() {
        StringBuilder builder = new StringBuilder(PASSWORD_LENGTH);
        for (int i = 0; i < PASSWORD_LENGTH; i++) {
            builder.append(PASSWORD_CHARS.charAt(random.nextInt(PASSWORD_CHARS.length())));
        }
        return builder.toString();
    }

    private ExtensionCredentialVO buildCredential(String extension, String endpointId,
                                                  String password, boolean reused) {
        return buildCredential(extension, endpointId, password, reused, DEFAULT_TRANSPORT);
    }

    private ExtensionCredentialVO buildCredential(String extension, String endpointId,
                                                  String password, boolean reused, String transport) {
        ExtensionCredentialVO vo = new ExtensionCredentialVO();
        vo.setExtension(extension);
        vo.setEndpointId(endpointId);
        vo.setUsername(endpointId);
        vo.setPassword(password);
        vo.setTransport(transport);
        vo.setContext(DEFAULT_CONTEXT);
        vo.setReused(reused);
        return vo;
    }
}
