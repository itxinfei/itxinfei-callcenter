package com.qidiangk.smart.aster.service.impl;

import com.qidiangk.smart.aster.constants.TaskStatusEnum;
import com.qidiangk.smart.aster.constants.TrunkConnectTypeEnum;
import com.qidiangk.smart.aster.constants.TrunkTypeEnum;
import com.qidiangk.smart.aster.dbs.dao.ivr.OutTaskDao;
import com.qidiangk.smart.aster.dbs.dao.number.CallDidDao;
import com.qidiangk.smart.aster.dbs.dao.route.CallRouteDao;
import com.qidiangk.smart.aster.dbs.dao.trunk.CallTrunkDao;
import com.qidiangk.smart.aster.dbs.dao.trunk.mapper.CallTrunkMapper;
import com.qidiangk.smart.aster.dbs.entity.ivr.OutTaskDO;
import com.qidiangk.smart.aster.dbs.entity.trunk.CallTrunkDO;
import com.qidiangk.smart.aster.pojo.vo.trunk.TrunkQueryVO;
import com.qidiangk.smart.aster.service.ICallTrunkService;
import com.qidiangk.smart.aster.service.support.TrunkProvisioner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.auth.utils.ShieldUtil;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.dbs.tenant.TenantContextHolder;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 线路中继服务实现
 * <p>
 * 业务规则：
 * <ul>
 *     <li>IP 对接按对端 IP/CIDR 识别，地址不能重复；外呼中继必须是单个 IP，CIDR 只用于呼入识别。</li>
 *     <li>账号认证按认证用户名识别，账号唯一；密码只写不读，编辑留空表示沿用原密码。</li>
 *     <li>停用中继会回收 Asterisk 端点，避免停用后仍能呼入/呼出。</li>
 *     <li>被路由引用的中继不允许删除，避免留下指向不存在中继的路由。</li>
 * </ul>
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallTrunkServiceImpl extends BaseServiceImpl<CallTrunkMapper, CallTrunkDO>
        implements ICallTrunkService {

    private static final String IP_PART = "(?:25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)";
    private static final Pattern IPV4 = Pattern.compile("^" + IP_PART + "(?:\\." + IP_PART + "){3}$");
    private static final Pattern IPV4_CIDR = Pattern.compile("^" + IP_PART + "(?:\\." + IP_PART + "){3}/(3[0-2]|[12]?\\d)$");
    private static final Pattern DOMAIN = Pattern.compile(
            "^(?=.{1,128}$)(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)*[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$");
    private static final Pattern LINE_NUMBER = Pattern.compile("^[0-9+*#]{2,32}$");
    private static final Pattern AUTH_USERNAME = Pattern.compile("^[A-Za-z0-9._@+-]{1,40}$");
    private static final Pattern PREFIX = Pattern.compile("^[0-9]{1,16}$");
    private static final Pattern FROM_USER = Pattern.compile("^[A-Za-z0-9._+-]{1,64}$");
    private static final Pattern TRANSPORT = Pattern.compile("^(udp|tcp|tls)$");
    private static final String DEFAULT_TENANT = "000000";

    private final CallTrunkDao callTrunkDao;
    private final CallRouteDao callRouteDao;
    private final CallDidDao callDidDao;
    private final OutTaskDao outTaskDao;
    private final TrunkProvisioner trunkProvisioner;

    @Override
    public Pg<CallTrunkDO> page(TrunkQueryVO query) {
        return callTrunkDao.page(query);
    }

    @Override
    public List<CallTrunkDO> listEnabled() {
        return callTrunkDao.listEnabled();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallTrunkDO trunk) {
        trunk.setTenantCode(resolveTenant(trunk.getTenantCode()));
        applyDefaults(trunk);
        normalize(trunk, null);
        checkUnique(trunk, null);
        boolean saved = save(trunk);
        if (saved) {
            trunkProvisioner.sync(trunk);
        }
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTrunk(CallTrunkDO trunk) {
        JpowerAssert.notNull(trunk.getId(), JpowerError.Business, "中继ID不能为空");
        CallTrunkDO old = getById(trunk.getId());
        JpowerAssert.notNull(old, JpowerError.Business, "中继不存在");
        String tenantCode = resolveTenant(old.getTenantCode());
        if (Fc.isNotBlank(trunk.getTenantCode()) && !Objects.equals(trunk.getTenantCode().trim(), tenantCode)) {
            JpowerAssert.isTrue(Boolean.FALSE, JpowerError.Business, "中继所属租户不可修改");
        }
        trunk.setTenantCode(tenantCode);
        if (Fc.isNull(trunk.getTrunkType())) {
            trunk.setTrunkType(old.getTrunkType());
        }
        if (Fc.isNull(trunk.getConnectType())) {
            trunk.setConnectType(old.getConnectType());
        }
        applyDefaults(trunk);
        normalize(trunk, old);
        checkUnique(trunk, trunk.getId());
        boolean updated = getMapper().updateAllFields(trunk) > 0;
        if (updated) {
            try {
                trunkProvisioner.sync(trunk);
            } catch (RuntimeException exception) {
                // 外部库没有事务，尽量把旧配置补回去，业务库仍由事务回滚
                try {
                    trunkProvisioner.sync(old);
                } catch (RuntimeException restoreException) {
                    log.error("中继配置回滚失败：trunk={}", trunk.getId(), restoreException);
                }
                throw exception;
            }
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallTrunkDO trunk = getById(id);
        JpowerAssert.notNull(trunk, JpowerError.Business, "中继不存在");
        JpowerAssert.notTrue(callDidDao.existsByTrunk(id), JpowerError.Business,
                "该中继仍绑定 DID，请先调整或删除相关 DID");
        JpowerAssert.notTrue(callRouteDao.existsOutboundTarget(trunk.getEndpoint()), JpowerError.Business,
                "该中继正被路由使用，请先调整或删除相关路由");
        JpowerAssert.notTrue(outTaskDao.exists(Wrappers.getQueryWrapper()
                        .eq(OutTaskDO::getLineId, trunk.getEndpoint())
                        .ne(OutTaskDO::getStatus, TaskStatusEnum.FINISH)),
                JpowerError.Business, "该中继仍被未结束的外呼任务使用，请先调整任务线路");
        boolean removed = removeById(id);
        if (removed && !Fc.isNull(id)) {
            trunkProvisioner.remove(id);
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        JpowerAssert.notNull(enabled, JpowerError.Business, "启用状态不能为空");
        CallTrunkDO trunk = getById(id);
        JpowerAssert.notNull(trunk, JpowerError.Business, "中继不存在");
        trunk.setEnabled(enabled);
        boolean updated = updateById(trunk);
        if (updated) {
            trunkProvisioner.sync(trunk);
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean syncToAsterisk(Long id) {
        CallTrunkDO trunk = getById(id);
        JpowerAssert.notNull(trunk, JpowerError.Business, "中继不存在");
        trunkProvisioner.sync(trunk);
        return true;
    }

    private void applyDefaults(CallTrunkDO trunk) {
        if (Fc.isNull(trunk.getTrunkType())) {
            trunk.setTrunkType(TrunkTypeEnum.BOTH);
        }
        if (Fc.isNull(trunk.getConnectType())) {
            trunk.setConnectType(TrunkConnectTypeEnum.IP);
        }
        if (Fc.isNull(trunk.getPort())) {
            trunk.setPort(5060);
        }
        if (Fc.isBlank(trunk.getTransport())) {
            trunk.setTransport("udp");
        }
        if (Fc.isNull(trunk.getMaxContacts())) {
            trunk.setMaxContacts(1);
        }
        if (Fc.isNull(trunk.getWaitAnswerSeconds())) {
            trunk.setWaitAnswerSeconds(30);
        }
        if (Fc.isNull(trunk.getAddZero())) {
            trunk.setAddZero(Boolean.FALSE);
        }
        if (Fc.isNull(trunk.getEnabled())) {
            trunk.setEnabled(Boolean.TRUE);
        }
    }

    /**
     * @param old 新增时为 null；编辑时用于沿用原密码
     */
    private void normalize(CallTrunkDO trunk, CallTrunkDO old) {
        trunk.setName(trimToNull(trunk.getName()));
        JpowerAssert.notNull(trunk.getName(), JpowerError.Business, "中继名称不能为空");
        JpowerAssert.isTrue(trunk.getName().length() <= 64, JpowerError.Business, "中继名称不能超过 64 个字符");

        trunk.setHost(trimToNull(trunk.getHost()));
        JpowerAssert.notNull(trunk.getHost(), JpowerError.Business, "对端地址不能为空");
        trunk.setHost(trunk.getHost().toLowerCase());
        checkHost(trunk);

        JpowerAssert.isTrue(trunk.getPort() >= 1 && trunk.getPort() <= 65535, JpowerError.Business,
                "端口需在 1-65535 之间");
        trunk.setTransport(trunk.getTransport().trim().toLowerCase());
        JpowerAssert.isTrue(TRANSPORT.matcher(trunk.getTransport()).matches(), JpowerError.Business,
                "传输协议只支持 udp、tcp、tls");

        trunk.setLineNumber(trimToNull(trunk.getLineNumber()));
        if (trunk.getLineNumber() != null) {
            JpowerAssert.isTrue(LINE_NUMBER.matcher(trunk.getLineNumber()).matches(), JpowerError.Business,
                    "线路号码只能是 2-32 位数字或 +*#：" + trunk.getLineNumber());
        }
        JpowerAssert.isTrue(trunk.getMaxContacts() >= 1 && trunk.getMaxContacts() <= 10, JpowerError.Business,
                "最大注册联系人数需在 1-10 之间");
        JpowerAssert.isTrue(trunk.getWaitAnswerSeconds() >= 5 && trunk.getWaitAnswerSeconds() <= 120,
                JpowerError.Business, "外呼等待接听需在 5-120 秒之间");

        trunk.setFromUser(trimToNull(trunk.getFromUser()));
        if (trunk.getFromUser() != null) {
            JpowerAssert.isTrue(FROM_USER.matcher(trunk.getFromUser()).matches(), JpowerError.Business,
                    "出局 From 用户只能是字母、数字、下划线、点、加号和中划线，最长 64 位");
        }
        trunk.setFromDomain(trimToNull(trunk.getFromDomain()));
        JpowerAssert.isTrue(trunk.getFromDomain() == null || trunk.getFromDomain().length() <= 128,
                JpowerError.Business, "出局 From 域不能超过 128 个字符");

        trunk.setPrefix(trimToNull(trunk.getPrefix()));
        if (trunk.getPrefix() != null) {
            JpowerAssert.isTrue(PREFIX.matcher(trunk.getPrefix()).matches(), JpowerError.Business,
                    "被叫号码前缀只能是 1-16 位数字");
        }
        trunk.setDescription(trimToNull(trunk.getDescription()));
        JpowerAssert.isTrue(trunk.getDescription() == null || trunk.getDescription().length() <= 255,
                JpowerError.Business, "描述不能超过 255 个字符");

        normalizeAuth(trunk, old);
    }

    private void checkHost(CallTrunkDO trunk) {
        if (TrunkConnectTypeEnum.IP.equals(trunk.getConnectType())) {
            boolean cidr = IPV4_CIDR.matcher(trunk.getHost()).matches();
            boolean singleIp = IPV4.matcher(trunk.getHost()).matches();
            JpowerAssert.isTrue(cidr || singleIp, JpowerError.Business, "IP 对接的对端地址必须是 IPv4 或 IPv4/CIDR");
            if (cidr) {
                JpowerAssert.notTrue(trunk.getTrunkType().canOutbound(), JpowerError.Business,
                        "需要外呼的中继不能使用 CIDR 网段，请填写具体对端 IP");
            }
        } else {
            boolean ip = IPV4.matcher(trunk.getHost()).matches();
            boolean domain = DOMAIN.matcher(trunk.getHost()).matches();
            JpowerAssert.isTrue(ip || domain, JpowerError.Business,
                    "账号认证的对端地址必须是 IPv4 或域名，不能包含 sip: 前缀或 CIDR");
        }
    }

    private void normalizeAuth(CallTrunkDO trunk, CallTrunkDO old) {
        if (TrunkConnectTypeEnum.AUTH.equals(trunk.getConnectType())) {
            trunk.setAuthUsername(trimToNull(trunk.getAuthUsername()));
            JpowerAssert.notNull(trunk.getAuthUsername(), JpowerError.Business, "账号认证方式必须填写认证账号");
            JpowerAssert.isTrue(AUTH_USERNAME.matcher(trunk.getAuthUsername()).matches(), JpowerError.Business,
                    "认证账号只能是字母、数字、下划线、点、@、加号和中划线，最长 40 位");
            String password = Fc.isBlank(trunk.getAuthPassword())
                    ? (old != null && TrunkConnectTypeEnum.AUTH.equals(old.getConnectType())
                    ? old.getAuthPassword() : null)
                    : trunk.getAuthPassword();
            JpowerAssert.notNull(password, JpowerError.Business, "账号认证方式必须填写认证密码");
            JpowerAssert.isTrue(password.length() >= 4 && password.length() <= 80, JpowerError.Business,
                    "认证密码长度需在 4-80 位之间");
            trunk.setAuthPassword(password);
        } else {
            // IP 对接不需要认证信息，切换方式时清掉，避免数据库残留旧密码
            trunk.setAuthUsername(null);
            trunk.setAuthPassword(null);
        }
    }

    private void checkUnique(CallTrunkDO trunk, Long excludeId) {
        JpowerAssert.notTrue(callTrunkDao.existsName(trunk.getName(), excludeId), JpowerError.Business,
                "中继名称已存在");
        if (TrunkConnectTypeEnum.IP.equals(trunk.getConnectType())) {
            String host = trunk.getHost();
            JpowerAssert.notTrue(callTrunkDao.existsHost(host, excludeId), JpowerError.Business,
                    "该对端地址已被其他 IP 对接中继使用：" + host);
        } else {
            JpowerAssert.notTrue(callTrunkDao.existsAuthUsername(trunk.getAuthUsername(), excludeId),
                    JpowerError.Business, "该认证账号已被其他中继使用：" + trunk.getAuthUsername());
        }
    }

    private String trimToNull(String value) {
        if (Fc.isBlank(value)) {
            return null;
        }
        return value.trim();
    }

    /**
     * 中继归属租户：请求指定优先；非平台超管只能使用当前租户。
     */
    private String resolveTenant(String tenantCode) {
        String current = TenantContextHolder.getTenantCode();
        if (Fc.isNotBlank(tenantCode)) {
            String target = tenantCode.trim();
            if (!ShieldUtil.isRoot()) {
                JpowerAssert.notEmpty(current, JpowerError.Auth, "当前登录用户缺少租户上下文");
                JpowerAssert.isTrue(Objects.equals(target, current.trim()), JpowerError.Auth,
                        "不能操作其他租户的数据");
            }
            return target;
        }
        return Fc.isBlank(current) ? DEFAULT_TENANT : current.trim();
    }
}
