package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.PositiveId;
import com.itxinfei.callcenter.aster.constants.TrunkEndpoint;
import com.itxinfei.callcenter.aster.dbs.dao.media.CallVoiceFileDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallDidDao;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.route.mapper.RouteMapper;
import com.itxinfei.callcenter.aster.dbs.dao.schedule.CallScheduleDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.dao.trunk.CallTrunkDao;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.route.RouteQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.route.RouteVO;
import com.itxinfei.callcenter.aster.service.ICallRouteService;
import com.itxinfei.callcenter.aster.service.support.ScheduleMatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 号码路由服务实现
 * <p>
 * 路由号码按正则保存，匹配时要求整个号码完全匹配；优先级数值越大越先命中。
 * 路由目标为坐席/技能组/放音时校验引用对象存在，外呼、SIP、IVR 暂存字符串，
 * 等对应模块（中继、SIP 路由、IVR 编排）落地后再补强校验。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallRouteServiceImpl extends BaseServiceImpl<RouteMapper, CallRouteDO>
        implements ICallRouteService {

    private static final int MAX_ROUTE_NUM_LENGTH = 128;
    private static final int MAX_ROUTE_VALUE_LENGTH = 128;

    private final CallRouteDao callRouteDao;
    private final CallScheduleDao callScheduleDao;
    private final CallSeatDao callSeatDao;
    private final CallSkillGroupDao callSkillGroupDao;
    private final CallVoiceFileDao callVoiceFileDao;
    private final CallTrunkDao callTrunkDao;
    private final CallDidDao callDidDao;
    private final ScheduleMatcher scheduleMatcher;

    @Override
    public Pg<RouteVO> page(RouteQueryVO query) {
        Pg<CallRouteDO> source = callRouteDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public RouteVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallRouteDO route) {
        if (Fc.isNull(route.getLevel())) {
            route.setLevel(0);
        }
        if (Fc.isNull(route.getType())) {
            route.setType(CallRouteDirectionEnum.INBOUND);
        }
        if (Fc.isNull(route.getRouteType())) {
            route.setRouteType(CallRouteTargetEnum.SKILL_GROUP);
        }
        if (Fc.isNull(route.getEnabled())) {
            route.setEnabled(Boolean.TRUE);
        }
        normalize(route);
        CallcenterAssert.notTrue(callRouteDao.existsName(route.getName(), null), CallcenterError.Business, "路由名称已存在");
        return save(route);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRoute(CallRouteDO route) {
        CallcenterAssert.notNull(route.getId(), CallcenterError.Business, "路由ID不能为空");
        CallRouteDO exist = getById(route.getId());
        CallcenterAssert.notNull(exist, CallcenterError.Business, "路由不存在");
        if (Fc.isNull(route.getType())) {
            route.setType(exist.getType());
        }
        if (Fc.isNull(route.getRouteType())) {
            route.setRouteType(exist.getRouteType());
        }
        normalize(route);
        CallcenterAssert.notTrue(callRouteDao.existsName(route.getName(), route.getId()), CallcenterError.Business,
                "路由名称已存在");
        boolean updated = updateById(route);
        // 日程被清空时 updateById 会忽略 null，必须单独把旧引用置空
        if (updated && Fc.isNull(route.getScheduleId())) {
            getMapper().clearSchedule(route.getId());
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "路由不存在");
        CallcenterAssert.notTrue(callDidDao.existsByRoute(id), CallcenterError.Business,
                "该路由仍绑定 DID，请先调整或删除相关 DID");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallRouteDO route = getById(id);
        CallcenterAssert.notNull(route, CallcenterError.Business, "路由不存在");
        route.setEnabled(enabled);
        return updateById(route);
    }

    @Override
    public RouteVO matchRoute(String number, Integer direction) {
        CallRouteDO route = match(number, direction);
        return route == null ? null : toVO(route);
    }

    @Override
    public CallRouteDO match(String number, Integer direction) {
        if (Fc.isBlank(number)) {
            return null;
        }
        List<CallRouteDO> routes = callRouteDao.listActive(CallRouteDirectionEnum.of(direction));
        for (CallRouteDO route : routes) {
            Pattern pattern;
            try {
                pattern = Pattern.compile(route.getRouteNum());
            } catch (PatternSyntaxException exception) {
                log.warn("路由 {} 的号码正则非法，已跳过：{}", route.getId(), exception.getDescription());
                continue;
            }
            if (!pattern.matcher(number.trim()).matches()) {
                continue;
            }
            if (!scheduleMatcher.isActive(route.getScheduleId(), LocalDateTime.now())) {
                continue;
            }
            return route;
        }
        return null;
    }

    /**
     * 去掉首尾空格、校验正则与优先级、校验目标类型对应的引用对象
     */
    private void normalize(CallRouteDO route) {
        route.setName(Fc.isBlank(route.getName()) ? null : route.getName().trim());
        CallcenterAssert.notNull(route.getName(), CallcenterError.Business, "路由名称不能为空");

        route.setRouteNum(Fc.isBlank(route.getRouteNum()) ? null : route.getRouteNum().trim());
        CallcenterAssert.notNull(route.getRouteNum(), CallcenterError.Business, "路由号码不能为空");
        CallcenterAssert.isTrue(route.getRouteNum().length() <= MAX_ROUTE_NUM_LENGTH, CallcenterError.Business,
                "路由号码不能超过 " + MAX_ROUTE_NUM_LENGTH + " 个字符");
        try {
            Pattern.compile(route.getRouteNum());
        } catch (PatternSyntaxException exception) {
            CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business,
                    "路由号码不是合法正则：" + exception.getDescription());
        }

        if (!Fc.isNull(route.getLevel())) {
            CallcenterAssert.isTrue(route.getLevel() >= 0 && route.getLevel() <= 10, CallcenterError.Business,
                    "优先级需在 0-10 之间");
        }
        if (!Fc.isNull(route.getScheduleId())) {
            CallcenterAssert.notNull(callScheduleDao.getById(route.getScheduleId()), CallcenterError.Business, "日程不存在");
        }

        route.setRouteValue(Fc.isBlank(route.getRouteValue()) ? null : route.getRouteValue().trim());
        CallcenterAssert.notNull(route.getRouteValue(), CallcenterError.Business, "路由目标值不能为空");
        CallcenterAssert.isTrue(route.getRouteValue().length() <= MAX_ROUTE_VALUE_LENGTH, CallcenterError.Business,
                "路由目标值不能超过 " + MAX_ROUTE_VALUE_LENGTH + " 个字符");
        checkTarget(route);
    }

    private void checkTarget(CallRouteDO route) {
        CallRouteTargetEnum target = Fc.isNull(route.getRouteType())
                ? CallRouteTargetEnum.SKILL_GROUP : route.getRouteType();
        Long targetId = parseTargetId(route.getRouteValue(), target);
        switch (target) {
            case SEAT -> {
                CallSeatDO seat = callSeatDao.getById(targetId);
                CallcenterAssert.notNull(seat, CallcenterError.Business, "路由目标坐席不存在");
                CallcenterAssert.isTrue(!Boolean.FALSE.equals(seat.getEnabled()), CallcenterError.Business,
                        "路由目标坐席已停用");
                CallcenterAssert.isTrue(Fc.isNotBlank(seat.getExtension()), CallcenterError.Business,
                        "路由目标坐席还没有绑定分机");
            }
            case SKILL_GROUP -> {
                CallSkillGroupDO group = callSkillGroupDao.getById(targetId);
                CallcenterAssert.notNull(group, CallcenterError.Business, "路由目标技能组不存在");
                CallcenterAssert.isTrue(!Boolean.FALSE.equals(group.getEnabled()), CallcenterError.Business,
                        "路由目标技能组已停用");
            }
            case VOICE -> {
                CallVoiceFileDO voice = callVoiceFileDao.getById(targetId);
                CallcenterAssert.notNull(voice, CallcenterError.Business, "路由目标语音文件不存在");
                CallcenterAssert.isTrue(!Boolean.FALSE.equals(voice.getEnabled()), CallcenterError.Business,
                        "路由目标语音文件已停用");
            }
            case OUTBOUND -> {
                CallcenterAssert.isTrue(CallRouteDirectionEnum.OUTBOUND.equals(route.getType()), CallcenterError.Business,
                        "外呼中继只能用于呼出路由");
                CallcenterAssert.isTrue(TrunkEndpoint.isValid(route.getRouteValue()), CallcenterError.Business,
                        "外呼中继的目标值应为 trunk_<中继ID>");
                Long trunkId = TrunkEndpoint.parse(route.getRouteValue());
                CallcenterAssert.notNull(trunkId, CallcenterError.Business, "外呼中继的目标值不正确");
                CallTrunkDO trunk = callTrunkDao.getById(trunkId);
                CallcenterAssert.notNull(trunk, CallcenterError.Business, "路由目标中继不存在");
                CallcenterAssert.notNull(trunk.getTrunkType(), CallcenterError.Business,
                        "中继「" + trunk.getName() + "」缺少用途配置");
                CallcenterAssert.isTrue(trunk.getTrunkType().canOutbound(), CallcenterError.Business,
                        "中继「" + trunk.getName() + "」不支持外呼");
                CallcenterAssert.isTrue(!Boolean.FALSE.equals(trunk.getEnabled()), CallcenterError.Business,
                        "中继「" + trunk.getName() + "」已停用，不能作为路由目标");
            }
            default -> {
                // SIP 地址与 IVR 编码是自由文本，格式校验等对应模块落地后再补
            }
        }
    }

    private CallRouteDO loadById(Long id) {
        CallRouteDO route = getById(id);
        CallcenterAssert.notNull(route, CallcenterError.Business, "路由不存在");
        return route;
    }

    private RouteVO toVO(CallRouteDO route) {
        RouteVO vo = new RouteVO();
        BeanUtils.copyProperties(route, vo);
        return vo;
    }

    private Long parseTargetId(String value, CallRouteTargetEnum target) {
        if (target == CallRouteTargetEnum.SEAT || target == CallRouteTargetEnum.SKILL_GROUP
                || target == CallRouteTargetEnum.VOICE) {
            CallcenterAssert.isTrue(PositiveId.isValid(value), CallcenterError.Business,
                    target.getLabel() + "的路由目标值应为数字ID：" + value);
            return PositiveId.parse(value);
        }
        return null;
    }
}
