package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.constants.TaskStatusEnum;
import com.itxinfei.callcenter.aster.constants.TrunkConnectTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.constants.TrunkTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.OutTaskDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallDidDao;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.mapper.CallTrunkMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkVO;
import com.itxinfei.callcenter.aster.service.ICallTrunkService;
import com.itxinfei.callcenter.aster.service.support.TenantScope;
import com.itxinfei.callcenter.aster.service.support.TrunkProvisioner;
import com.itxinfei.callcenter.aster.utils.NumberRules;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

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
 * @author itxinfei（心飞为你飞）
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
    private static final Pattern AUTH_USERNAME = Pattern.compile("^[A-Za-z0-9._@+-]{1,40}$");
    private static final Pattern PREFIX = Pattern.compile("^[0-9]{1,16}$");
    private static final Pattern FROM_USER = Pattern.compile("^[A-Za-z0-9._+-]{1,64}$");
    private static final Pattern TRANSPORT = Pattern.compile("^(udp|tcp|tls)$");

    private final CallTrunkDao callTrunkDao;
    private final CallRouteDao callRouteDao;
    private final CallDidDao callDidDao;
    private final OutTaskDao outTaskDao;
    private final TrunkProvisioner trunkProvisioner;

    @Override
    public Pg<TrunkVO> page(TrunkQueryVO query) {
        Pg<CallTrunkDO> source = callTrunkDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public List<TrunkVO> listEnabled() {
        return callTrunkDao.listEnabled().stream().map(this::toVO).toList();
    }

    @Override
    public TrunkVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallTrunkDO trunk) {
        trunk.setTenantCode(TenantScope.current(trunk.getTenantCode()));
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
        CallcenterAssert.notNull(trunk.getId(), CallcenterError.Business, "中继ID不能为空");
        CallTrunkDO old = getById(trunk.getId());
        CallcenterAssert.notNull(old, CallcenterError.Business, "中继不存在");
        String tenantCode = TenantScope.current();
        if (Fc.isNotBlank(trunk.getTenantCode()) && !Objects.equals(trunk.getTenantCode().trim(), tenantCode)) {
            CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business, "中继所属租户不可修改");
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
        CallcenterAssert.notNull(trunk, CallcenterError.Business, "中继不存在");
        CallcenterAssert.notTrue(callDidDao.existsByTrunk(id), CallcenterError.Business,
                "该中继仍绑定 DID，请先调整或删除相关 DID");
        CallcenterAssert.notTrue(callRouteDao.existsOutboundTarget(trunk.getEndpoint()), CallcenterError.Business,
                "该中继正被路由使用，请先调整或删除相关路由");
        CallcenterAssert.notTrue(outTaskDao.exists(Wrappers.getQueryWrapper()
                        .eq(OutTaskDO::getLineId, trunk.getEndpoint())
                        .ne(OutTaskDO::getStatus, TaskStatusEnum.FINISH)),
                CallcenterError.Business, "该中继仍被未结束的外呼任务使用，请先调整任务线路");
        boolean removed = removeById(id);
        if (removed && !Fc.isNull(id)) {
            trunkProvisioner.remove(id);
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallTrunkDO trunk = getById(id);
        CallcenterAssert.notNull(trunk, CallcenterError.Business, "中继不存在");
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
        CallcenterAssert.notNull(trunk, CallcenterError.Business, "中继不存在");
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
        trunk.setName(StrUtil.trimToNull(trunk.getName()));
        CallcenterAssert.notNull(trunk.getName(), CallcenterError.Business, "中继名称不能为空");
        CallcenterAssert.isTrue(trunk.getName().length() <= 64, CallcenterError.Business, "中继名称不能超过 64 个字符");

        trunk.setHost(StrUtil.trimToNull(trunk.getHost()));
        CallcenterAssert.notNull(trunk.getHost(), CallcenterError.Business, "对端地址不能为空");
        trunk.setHost(trunk.getHost().toLowerCase());
        checkHost(trunk);

        CallcenterAssert.isTrue(trunk.getPort() >= 1 && trunk.getPort() <= 65535, CallcenterError.Business,
                "端口需在 1-65535 之间");
        trunk.setTransport(trunk.getTransport().trim().toLowerCase());
        CallcenterAssert.isTrue(TRANSPORT.matcher(trunk.getTransport()).matches(), CallcenterError.Business,
                "传输协议只支持 udp、tcp、tls");

        trunk.setLineNumber(StrUtil.trimToNull(trunk.getLineNumber()));
        if (trunk.getLineNumber() != null) {
            CallcenterAssert.isTrue(NumberRules.isDialable(trunk.getLineNumber()), CallcenterError.Business,
                    "线路号码只能是 2-32 位数字或 +*#：" + trunk.getLineNumber());
        }
        CallcenterAssert.isTrue(trunk.getMaxContacts() >= 1 && trunk.getMaxContacts() <= 10, CallcenterError.Business,
                "最大注册联系人数需在 1-10 之间");
        CallcenterAssert.isTrue(trunk.getWaitAnswerSeconds() >= 5 && trunk.getWaitAnswerSeconds() <= 120,
                CallcenterError.Business, "外呼等待接听需在 5-120 秒之间");

        trunk.setFromUser(StrUtil.trimToNull(trunk.getFromUser()));
        if (trunk.getFromUser() != null) {
            CallcenterAssert.isTrue(FROM_USER.matcher(trunk.getFromUser()).matches(), CallcenterError.Business,
                    "出局 From 用户只能是字母、数字、下划线、点、加号和中划线，最长 64 位");
        }
        trunk.setFromDomain(StrUtil.trimToNull(trunk.getFromDomain()));
        CallcenterAssert.isTrue(trunk.getFromDomain() == null || trunk.getFromDomain().length() <= 128,
                CallcenterError.Business, "出局 From 域不能超过 128 个字符");

        trunk.setPrefix(StrUtil.trimToNull(trunk.getPrefix()));
        if (trunk.getPrefix() != null) {
            CallcenterAssert.isTrue(PREFIX.matcher(trunk.getPrefix()).matches(), CallcenterError.Business,
                    "被叫号码前缀只能是 1-16 位数字");
        }
        trunk.setDescription(StrUtil.trimToNull(trunk.getDescription()));
        CallcenterAssert.isTrue(trunk.getDescription() == null || trunk.getDescription().length() <= 255,
                CallcenterError.Business, "描述不能超过 255 个字符");

        normalizeAuth(trunk, old);
    }

    private void checkHost(CallTrunkDO trunk) {
        if (TrunkConnectTypeEnum.IP.equals(trunk.getConnectType())) {
            boolean cidr = IPV4_CIDR.matcher(trunk.getHost()).matches();
            boolean singleIp = IPV4.matcher(trunk.getHost()).matches();
            CallcenterAssert.isTrue(cidr || singleIp, CallcenterError.Business, "IP 对接的对端地址必须是 IPv4 或 IPv4/CIDR");
            if (cidr) {
                CallcenterAssert.notTrue(trunk.getTrunkType().canOutbound(), CallcenterError.Business,
                        "需要外呼的中继不能使用 CIDR 网段，请填写具体对端 IP");
            }
        } else {
            boolean ip = IPV4.matcher(trunk.getHost()).matches();
            boolean domain = DOMAIN.matcher(trunk.getHost()).matches();
            CallcenterAssert.isTrue(ip || domain, CallcenterError.Business,
                    "账号认证的对端地址必须是 IPv4 或域名，不能包含 sip: 前缀或 CIDR");
        }
    }

    private void normalizeAuth(CallTrunkDO trunk, CallTrunkDO old) {
        if (TrunkConnectTypeEnum.AUTH.equals(trunk.getConnectType())) {
            trunk.setAuthUsername(StrUtil.trimToNull(trunk.getAuthUsername()));
            CallcenterAssert.notNull(trunk.getAuthUsername(), CallcenterError.Business, "账号认证方式必须填写认证账号");
            CallcenterAssert.isTrue(AUTH_USERNAME.matcher(trunk.getAuthUsername()).matches(), CallcenterError.Business,
                    "认证账号只能是字母、数字、下划线、点、@、加号和中划线，最长 40 位");
            String password = Fc.isBlank(trunk.getAuthPassword())
                    ? (old != null && TrunkConnectTypeEnum.AUTH.equals(old.getConnectType())
                    ? old.getAuthPassword() : null)
                    : trunk.getAuthPassword();
            CallcenterAssert.notNull(password, CallcenterError.Business, "账号认证方式必须填写认证密码");
            CallcenterAssert.isTrue(password.length() >= 4 && password.length() <= 80, CallcenterError.Business,
                    "认证密码长度需在 4-80 位之间");
            trunk.setAuthPassword(password);
        } else {
            // IP 对接不需要认证信息，切换方式时清掉，避免数据库残留旧密码
            trunk.setAuthUsername(null);
            trunk.setAuthPassword(null);
        }
    }

    private void checkUnique(CallTrunkDO trunk, Long excludeId) {
        CallcenterAssert.notTrue(callTrunkDao.existsName(trunk.getName(), excludeId), CallcenterError.Business,
                "中继名称已存在");
        if (TrunkConnectTypeEnum.IP.equals(trunk.getConnectType())) {
            String host = trunk.getHost();
            CallcenterAssert.notTrue(callTrunkDao.existsHost(host, excludeId), CallcenterError.Business,
                    "该对端地址已被其他 IP 对接中继使用：" + host);
        } else {
            CallcenterAssert.notTrue(callTrunkDao.existsAuthUsername(trunk.getAuthUsername(), excludeId),
                    CallcenterError.Business, "该认证账号已被其他中继使用：" + trunk.getAuthUsername());
        }
    }

    /**
     * 详情链路统一走这里：既给控制器出 VO，也保证内部校验失败时报的是同一句业务提示。
     */
    private CallTrunkDO loadById(Long id) {
        CallTrunkDO trunk = getById(id);
        CallcenterAssert.notNull(trunk, CallcenterError.Business, "中继不存在");
        return trunk;
    }

    /**
     * 只带业务字段与派生端点；认证密码与实体一致——只写不回显。
     */
    private TrunkVO toVO(CallTrunkDO trunk) {
        TrunkVO vo = new TrunkVO();
        BeanUtils.copyProperties(trunk, vo);
        vo.setEndpoint(TrunkEndpoint.of(vo.getId()));
        return vo;
    }
}
