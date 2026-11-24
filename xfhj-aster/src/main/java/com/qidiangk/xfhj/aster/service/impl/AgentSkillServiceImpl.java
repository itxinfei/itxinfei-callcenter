package com.qidiangk.xfhj.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.qidiangk.xfhj.aster.constants.SkillActionTypeEnum;
import com.qidiangk.xfhj.aster.constants.SkillHookPointEnum;
import com.qidiangk.xfhj.aster.constants.SkillTypeEnum;
import com.qidiangk.xfhj.aster.dbs.dao.agent.AgentSkillDao;
import com.qidiangk.xfhj.aster.dbs.dao.agent.CallAgentDao;
import com.qidiangk.xfhj.aster.dbs.dao.agent.mapper.AgentSkillMapper;
import com.qidiangk.xfhj.aster.dbs.dao.agent.mapper.SkillAdminMapper;
import com.qidiangk.xfhj.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.xfhj.aster.dbs.entity.agent.AgentSkillDO;
import com.qidiangk.xfhj.aster.pojo.vo.skill.AgentSkillListVO;
import com.qidiangk.xfhj.aster.pojo.vo.skill.SkillQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.skill.SkillSimulateDTO;
import com.qidiangk.xfhj.aster.pojo.vo.skill.SkillSimulateVO;
import com.qidiangk.xfhj.aster.realtime.intercept.TurnContext;
import com.qidiangk.xfhj.aster.realtime.skill.dto.ActionDTO;
import com.qidiangk.xfhj.aster.realtime.skill.dto.RuleDTO;
import com.qidiangk.xfhj.aster.realtime.skill.engine.SkillConditionMatcher;
import com.qidiangk.xfhj.aster.realtime.skill.utils.SkillConstants;
import com.qidiangk.xfhj.aster.service.IAgentSkillService;
import com.qidiangk.xfhj.user.api.cache.UserCache;
import com.qidiangk.xfhj.user.api.dto.CoreUserDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 智能体技能 Service 实现
 * <p>
 * 校验口径对齐运行期（{@code SkillRegistry} / {@code SkillActionExecutor}）：
 * 注册期会被跳过或运行期永远不生效的配置，在保存时就拒绝，而不是等通话里才发现没反应。
 * <ul>
 *     <li>工具型必须有 snake 编码（同智能体内唯一），挂载点与条件清空。</li>
 *     <li>链路型必须有挂载点，动作类型必须在该挂载点允许集合内（例如电话接通时不能播固定话术）。</li>
 *     <li>HTTP 动作必须有 http(s) 地址；代替 AI 回复时必须填回复内容。</li>
 * </ul>
 *
 * @author 心飞
 */
@Service
@RequiredArgsConstructor
public class AgentSkillServiceImpl extends BaseServiceImpl<AgentSkillMapper, AgentSkillDO>
        implements IAgentSkillService {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{0,63}$");
    private static final int MAX_NAME = 50;
    private static final int MAX_CODE = 50;
    private static final int MAX_DESCRIPTION = 999;

    /** 与 SkillActionExecutor 的挂载点动作白名单保持一致 */
    private static final Map<SkillHookPointEnum, Set<SkillActionTypeEnum>> ALLOWED_ACTIONS = Map.of(
            SkillHookPointEnum.ON_SESSION_START, EnumSet.of(SkillActionTypeEnum.HTTP, SkillActionTypeEnum.HANGUP,
                    SkillActionTypeEnum.TRANSFER, SkillActionTypeEnum.SMS, SkillActionTypeEnum.VARIABLE),
            SkillHookPointEnum.INTERCEPT_USER_TEXT, EnumSet.allOf(SkillActionTypeEnum.class),
            SkillHookPointEnum.BEFORE_TURN, EnumSet.of(SkillActionTypeEnum.HTTP, SkillActionTypeEnum.HANGUP,
                    SkillActionTypeEnum.TRANSFER, SkillActionTypeEnum.SMS, SkillActionTypeEnum.VARIABLE),
            SkillHookPointEnum.AFTER_TURN, EnumSet.allOf(SkillActionTypeEnum.class),
            SkillHookPointEnum.ON_SESSION_END, EnumSet.of(SkillActionTypeEnum.HTTP, SkillActionTypeEnum.SMS,
                    SkillActionTypeEnum.VARIABLE));

    private final AgentSkillDao agentSkillDao;
    private final CallAgentDao callAgentDao;
    private final SkillAdminMapper skillAdminMapper;
    private final SkillConditionMatcher skillConditionMatcher;

    @Override
    public Pg<AgentSkillListVO> page(SkillQueryVO query) {
        SkillHookPointEnum hookPoint = resolveHookPoint(query.getHookPoint());
        Pg<AgentSkillDO> source = agentSkillDao.page(query, hookPoint);
        List<AgentSkillListVO> list = source.getList().stream().map(this::toVO).toList();
        return Pg.of(source.getTotal(), list);
    }

    /** 查询参数传的是枚举值（interceptUserText），不能直接绑定到 @JsonValue 枚举，这里手工转换 */
    private SkillHookPointEnum resolveHookPoint(String value) {
        if (Fc.isBlank(value)) {
            return null;
        }
        for (SkillHookPointEnum item : SkillHookPointEnum.values()) {
            if (item.getValue().equalsIgnoreCase(value.trim()) || item.name().equalsIgnoreCase(value.trim())) {
                return item;
            }
        }
        JpowerAssert.isTrue(false, JpowerError.Business, "挂载点不存在：" + value);
        return null;
    }

    @Override
    public AgentSkillDO detail(Long id) {
        JpowerAssert.notNull(id, JpowerError.Business, "技能ID不能为空");
        AgentSkillDO skill = getById(id);
        JpowerAssert.notNull(skill, JpowerError.Business, "技能不存在");
        return skill;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(AgentSkillDO skill) {
        skill.setId(null);
        normalize(skill, null);
        return save(skill);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(AgentSkillDO skill) {
        JpowerAssert.notNull(skill.getId(), JpowerError.Business, "技能ID不能为空");
        JpowerAssert.notNull(getById(skill.getId()), JpowerError.Business, "技能不存在");
        normalize(skill, skill.getId());
        String conditionJson = skill.getConditionJson() == null ? null : JSONUtil.toJsonStr(skill.getConditionJson());
        String actionJson = skill.getActionJson() == null ? null : JSONUtil.toJsonStr(skill.getActionJson());
        return skillAdminMapper.updateAllFields(skill, conditionJson, actionJson) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        JpowerAssert.notNull(getById(id), JpowerError.Business, "技能不存在");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        JpowerAssert.notNull(enabled, JpowerError.Business, "启用状态不能为空");
        JpowerAssert.notNull(getById(id), JpowerError.Business, "技能不存在");
        return agentSkillDao.enable(id, enabled);
    }

    @Override
    public SkillSimulateVO simulate(Long id, SkillSimulateDTO dto) {
        AgentSkillDO skill = detail(id);
        SkillSimulateVO vo = new SkillSimulateVO();
        vo.setId(skill.getId());
        vo.setSkillName(skill.getSkillName());
        vo.setSkillType(skill.getSkillType());
        vo.setHookPoint(skill.getHookPoint());
        vo.setActionType(skill.getActionJson() == null ? null : skill.getActionJson().getType());
        vo.setEnabled(skill.getEnabled());
        vo.setRuleSummary(summarize(skill.getConditionJson()));

        if (SkillTypeEnum.FUNCTION == skill.getSkillType()) {
            // 工具型没有触发条件，由模型按描述自行决定调用，试跑只能确认配置结构
            vo.setMatched(Boolean.TRUE);
            vo.setNote(appendDisabledNote("工具型技能没有触发条件，由模型按技能描述决定调用；试跑只做结构自检。", skill));
            return vo;
        }

        TurnContext context = new TurnContext(null, "simulate-" + id);
        context.getTurnSeq().set(Fc.toInt(dto.getTurnSeq(), 1));
        context.setUserText(dto.getUserText());
        context.setBotText(dto.getBotText());
        long durationMinutes = Math.max(0, Fc.toInt(dto.getDurationMinutes(), 0));
        context.attr(SkillConstants.ATTR_CALL_START_MS, System.currentTimeMillis() - durationMinutes * 60000L);
        if (Fc.notNull(dto.getVariables())) {
            dto.getVariables().forEach((key, value) -> {
                if (Fc.isNotBlank(key) && Fc.notNull(value)) {
                    context.attr(key, value);
                }
            });
        }

        boolean matched = skillConditionMatcher.matchSync(skill.getConditionJson(), context);
        vo.setMatched(matched);

        StringBuilder note = new StringBuilder();
        if (skillConditionMatcher.containsModelRule(skill.getConditionJson())) {
            note.append("含「模型理解」规则的技能需要真实大模型判定，试跑按未命中处理，最终以真实通话为准；");
        }
        if (Fc.isEmpty(skill.getConditionJson() == null ? null : skill.getConditionJson().getRules())) {
            note.append("该技能未配置规则，按运行期口径视为无条件触发；");
        }
        note.append("试跑只评估触发条件，不会执行动作、不会发起呼叫。");
        vo.setNote(appendDisabledNote(note.toString(), skill));
        return vo;
    }

    /** 停用技能在真实通话里不会装配，试跑结果要明确提示，避免误判 */
    private String appendDisabledNote(String note, AgentSkillDO skill) {
        if (Boolean.FALSE.equals(skill.getEnabled())) {
            return note + "注意：该技能当前已停用，真实通话不会装配。";
        }
        return note;
    }

    /** 规则摘要：把 JSON 条件翻译成人话，试跑时用来核对样例数据打到了哪条规则 */
    private List<String> summarize(RuleDTO rule) {
        if (Fc.isNull(rule) || Fc.isEmpty(rule.getRules())) {
            return List.of();
        }
        return rule.getRules().stream().map(item -> {
            if (Fc.isNull(item) || Fc.isNull(item.getType())) {
                return "未识别规则";
            }
            return switch (item.getType()) {
                case KEYWORD -> {
                    RuleDTO.KeyWord keyword = (RuleDTO.KeyWord) item;
                    String roles = Fc.isEmpty(keyword.getRole()) ? "用户"
                            : keyword.getRole().stream()
                            .map(role -> "ai".equalsIgnoreCase(role) ? "AI" : "user".equalsIgnoreCase(role) ? "用户" : role)
                            .collect(java.util.stream.Collectors.joining("/"));
                    String mode = switch (Fc.toInt(keyword.getMatchType(), 1)) {
                        case 0 -> "正则 " + StrUtil.blankToDefault(keyword.getRegex(), "未填");
                        case 2 -> "精准 " + String.join("、", Fc.isEmpty(keyword.getKeyword()) ? List.of("未填") : keyword.getKeyword());
                        default -> "包含 " + String.join("、", Fc.isEmpty(keyword.getKeyword()) ? List.of("未填") : keyword.getKeyword());
                    };
                    yield "关键词（" + roles + "）：" + mode;
                }
                case MODEL -> "模型理解：" + StrUtil.blankToDefault(((RuleDTO.Model) item).getPrompt(), "未填提示词");
                case ROUND -> {
                    RuleDTO.TurnCount round = (RuleDTO.TurnCount) item;
                    List<String> ranges = Fc.isEmpty(round.getTurns()) ? List.of("未配置")
                            : round.getTurns().stream()
                            .map(turn -> turn.getMin() + "~" + (Fc.isNull(turn.getMax()) ? "不限" : turn.getMax()) + " 轮")
                            .toList();
                    yield "交互轮次：" + String.join("、", ranges);
                }
                case DURATION -> {
                    RuleDTO.CallDuration duration = (RuleDTO.CallDuration) item;
                    yield "通话时长：" + duration.getMin() + "~" + (Fc.isNull(duration.getMax()) ? "不限" : duration.getMax()) + " 分钟";
                }
                case TIME -> {
                    RuleDTO.Time time = (RuleDTO.Time) item;
                    List<String> slots = Fc.isEmpty(time.getTimeSlots()) ? List.of("未配置")
                            : time.getTimeSlots().stream().map(slot -> slot.getStart() + "-" + slot.getEnd()).toList();
                    yield "当前时间：" + String.join("、", slots);
                }
                case VARIABLE -> {
                    RuleDTO.Variable variable = (RuleDTO.Variable) item;
                    List<String> conditions = Fc.isEmpty(variable.getConditions()) ? List.of("未配置")
                            : variable.getConditions().stream()
                            .map(condition -> condition.getVariableName() + " " + condition.getOperator() + " " + condition.getVariableValue())
                            .toList();
                    yield "变量判断：" + String.join("、", conditions);
                }
            };
        }).toList();
    }

    private AgentSkillListVO toVO(AgentSkillDO skill) {
        AgentSkillListVO vo = new AgentSkillListVO();
        vo.setId(skill.getId());
        vo.setAgentId(skill.getAgentId());
        vo.setSkillName(skill.getSkillName());
        vo.setSkillCode(skill.getSkillCode());
        vo.setDescription(skill.getDescription());
        vo.setSkillType(skill.getSkillType());
        vo.setHookPoint(skill.getHookPoint());
        vo.setActionType(skill.getActionJson() == null ? null : skill.getActionJson().getType());
        vo.setOrderNo(skill.getOrderNo());
        vo.setEnabled(skill.getEnabled());
        vo.setCreateTime(skill.getCreateTime());
        if (Fc.notNull(skill.getCreateUser())) {
            CoreUserDTO user = UserCache.getById(skill.getCreateUser());
            if (Fc.notNull(user)) {
                vo.setCreateUserName(StrUtil.blankToDefault(user.getNickName(), user.getLoginId()));
            }
        }
        return vo;
    }

    private void normalize(AgentSkillDO skill, Long excludeId) {
        JpowerAssert.notNull(skill.getAgentId(), JpowerError.Business, "请选择所属智能体");
        AgentDO agent = callAgentDao.getById(skill.getAgentId());
        JpowerAssert.notNull(agent, JpowerError.Business, "所选智能体不存在，请刷新后重新选择");

        skill.setSkillName(trim(skill.getSkillName()));
        JpowerAssert.notNull(skill.getSkillName(), JpowerError.Business, "技能名称不能为空");
        JpowerAssert.isTrue(skill.getSkillName().length() <= MAX_NAME, JpowerError.Business,
                "技能名称不能超过 " + MAX_NAME + " 个字符");

        skill.setDescription(trim(skill.getDescription()));
        JpowerAssert.notNull(skill.getDescription(), JpowerError.Business, "技能描述不能为空");
        JpowerAssert.isTrue(skill.getDescription().length() <= MAX_DESCRIPTION, JpowerError.Business,
                "技能描述不能超过 " + MAX_DESCRIPTION + " 个字符");

        SkillTypeEnum skillType = skill.getSkillType();
        JpowerAssert.notNull(skillType, JpowerError.Business, "请选择技能类型");
        skill.setSkillCode(trim(skill.getSkillCode()));
        if (SkillTypeEnum.FUNCTION == skillType) {
            JpowerAssert.notNull(skill.getSkillCode(), JpowerError.Business, "工具型技能必须填写技能编码（模型路由键）");
        }
        if (skill.getSkillCode() != null) {
            JpowerAssert.isTrue(skill.getSkillCode().length() <= MAX_CODE, JpowerError.Business,
                    "技能编码不能超过 " + MAX_CODE + " 个字符");
            JpowerAssert.isTrue(CODE_PATTERN.matcher(skill.getSkillCode()).matches(), JpowerError.Business,
                    "技能编码只能用蛇形命名：小写字母开头，仅含小写字母、数字、下划线，如 query_order");
            JpowerAssert.isTrue(!agentSkillDao.codeExistSameAgent(skill.getAgentId(), skill.getSkillCode(), excludeId),
                    JpowerError.Business, "同一智能体下技能编码已存在：" + skill.getSkillCode());
        }

        ActionDTO action = skill.getActionJson();
        JpowerAssert.notNull(action, JpowerError.Business, "请配置技能执行动作");
        JpowerAssert.notNull(action.getType(), JpowerError.Business, "请选择执行动作类型");
        normalizeAction(action);
        validateParameters(action);

        if (SkillTypeEnum.FUNCTION == skillType) {
            skill.setHookPoint(null);
            skill.setConditionJson(null);
            skill.setOrderNo(0);
        } else {
            JpowerAssert.notNull(skill.getHookPoint(), JpowerError.Business, "链路型技能必须选择挂载点");
            Set<SkillActionTypeEnum> allowed = ALLOWED_ACTIONS.get(skill.getHookPoint());
            JpowerAssert.isTrue(allowed != null && allowed.contains(action.getType()), JpowerError.Business,
                    String.format("挂载点「%s」不允许执行「%s」，请换动作或换挂载点",
                            skill.getHookPoint().getName(), action.getType().getName()));
            JpowerAssert.notNull(skill.getConditionJson(), JpowerError.Business, "链路型技能必须配置触发条件（无条件可配置空规则集）");
            normalizeRule(skill.getConditionJson());
            if (skill.getOrderNo() == null) {
                skill.setOrderNo(0);
            }
            JpowerAssert.isTrue(skill.getOrderNo() >= 0, JpowerError.Business, "链内顺序不能为负");
        }
        if (skill.getEnabled() == null) {
            skill.setEnabled(Boolean.TRUE);
        }
    }

    private void normalizeAction(ActionDTO action) {
        SkillActionTypeEnum type = action.getType();
        switch (type) {
            case HTTP -> {
                ActionDTO.Http http = action.getHttp();
                JpowerAssert.notNull(http, JpowerError.Business, "三方接口动作需要填写接口配置");
                http.setUrl(trim(http.getUrl()));
                JpowerAssert.notNull(http.getUrl(), JpowerError.Business, "三方接口地址不能为空");
                JpowerAssert.isTrue(http.getUrl().matches("^https?://.+"), JpowerError.Business,
                        "三方接口地址必须以 http:// 或 https:// 开头");
                if (http.getTimeoutMs() < 500 || http.getTimeoutMs() > 30000) {
                    JpowerAssert.isTrue(false, JpowerError.Business, "接口超时需在 500-30000 毫秒之间");
                }
                if (http.getReplaceAi() == null) {
                    http.setReplaceAi(Boolean.FALSE);
                }
                if (Boolean.TRUE.equals(http.getReplaceAi())) {
                    http.setContent(trim(http.getContent()));
                    JpowerAssert.notNull(http.getContent(), JpowerError.Business,
                            "代替 AI 回复时必须填写回复内容，否则该动作不会被认领");
                }
            }
            case SAY -> {
                JpowerAssert.notNull(action.getSay(), JpowerError.Business, "播放话术动作需要填写话术内容");
                action.getSay().setContent(trim(action.getSay().getContent()));
                JpowerAssert.notNull(action.getSay().getContent(), JpowerError.Business, "播放话术内容不能为空");
            }
            case INSTRUCTION_SAY -> {
                JpowerAssert.notNull(action.getInstruction(), JpowerError.Business, "指令驱动播报需要填写指令内容");
                action.getInstruction().setContent(trim(action.getInstruction().getContent()));
                JpowerAssert.notNull(action.getInstruction().getContent(), JpowerError.Business, "指令内容不能为空");
            }
            case TRANSFER -> {
                ActionDTO.Transfer transfer = action.getTransfer();
                JpowerAssert.notNull(transfer, JpowerError.Business, "转人工动作需要填写坐席组");
                transfer.setSeatName(trim(transfer.getSeatName()));
                JpowerAssert.notNull(transfer.getSeatName(), JpowerError.Business, "转接坐席组不能为空");
                if (transfer.getRingTime() == null) {
                    transfer.setRingTime(10);
                }
                JpowerAssert.isTrue(transfer.getRingTime() >= 1 && transfer.getRingTime() <= 60, JpowerError.Business,
                        "振铃时长需在 1-60 秒之间");
            }
            case SMS -> {
                ActionDTO.Sms sms = action.getSms();
                JpowerAssert.notNull(sms, JpowerError.Business, "发送短信动作需要填写短信配置");
                sms.setSmsCode(trim(sms.getSmsCode()));
                sms.setPhone(trim(sms.getPhone()));
                JpowerAssert.notNull(sms.getSmsCode(), JpowerError.Business, "短信编码不能为空");
                JpowerAssert.notNull(sms.getPhone(), JpowerError.Business, "手机号码不能为空（支持 ${phone} 等占位符）");
            }
            case VARIABLE -> {
                ActionDTO.Variable variable = action.getVariable();
                JpowerAssert.notNull(variable, JpowerError.Business, "写入变量动作需要填写变量列表");
                JpowerAssert.isTrue(Fc.isNotEmpty(variable.getVariables()), JpowerError.Business, "变量列表不能为空");
                variable.getVariables().forEach(val -> {
                    JpowerAssert.notNull(val, JpowerError.Business, "变量项不能为空");
                    val.setName(trim(val.getName()));
                    val.setValue(trim(val.getValue()));
                    JpowerAssert.notNull(val.getName(), JpowerError.Business, "变量名不能为空");
                    JpowerAssert.notNull(val.getValue(), JpowerError.Business, "变量值不能为空");
                });
            }
            case HANGUP -> { /* 挂机无必填项，结束语可选 */ }
            default -> JpowerAssert.isTrue(false, JpowerError.Business, "暂不支持的执行动作类型：" + type);
        }
    }

    private void validateParameters(ActionDTO action) {
        ActionDTO.Parameters parameters = action.getParameters();
        if (parameters == null || Fc.isEmpty(parameters.getRequired())) {
            return;
        }
        parameters.getRequired().forEach(name -> JpowerAssert.isTrue(
                parameters.getProperties().containsKey(name), JpowerError.Business,
                "必填参数「" + name + "」未在参数结构中定义"));
    }

    private void normalizeRule(RuleDTO rule) {
        JpowerAssert.notNull(rule.getLogic(), JpowerError.Business, "触发条件需要选择规则组合逻辑（AND / OR）");
        if (Fc.isEmpty(rule.getRules())) {
            return;
        }
        rule.getRules().forEach(item -> {
            JpowerAssert.notNull(item, JpowerError.Business, "规则项不能为空");
            JpowerAssert.notNull(item.getType(), JpowerError.Business, "规则项需要选择类型");
            switch (item.getType()) {
                case KEYWORD -> {
                    RuleDTO.KeyWord keyword = (RuleDTO.KeyWord) item;
                    JpowerAssert.isTrue(Fc.isNotEmpty(keyword.getRole()), JpowerError.Business,
                            "关键词规则需要选择识别角色（用户 / AI）");
                    JpowerAssert.notNull(keyword.getMatchType(), JpowerError.Business, "关键词规则需要选择匹配方式");
                    if (keyword.getMatchType() == 0) {
                        JpowerAssert.notNull(trim(keyword.getRegex()), JpowerError.Business,
                                "正则匹配方式必须填写正则表达式");
                    } else {
                        JpowerAssert.isTrue(Fc.isNotEmpty(keyword.getKeyword()), JpowerError.Business,
                                "关键词匹配方式必须至少填一个关键词");
                    }
                }
                case MODEL -> JpowerAssert.notNull(trim(((RuleDTO.Model) item).getPrompt()), JpowerError.Business,
                        "模型理解规则需要填写提示词");
                case DURATION -> {
                    RuleDTO.CallDuration duration = (RuleDTO.CallDuration) item;
                    JpowerAssert.notNull(duration.getMin(), JpowerError.Business, "通话时长规则需要填写最小分钟数");
                    JpowerAssert.isTrue(duration.getMin() >= 0, JpowerError.Business, "通话时长最小值不能为负");
                    if (duration.getMax() != null) {
                        JpowerAssert.isTrue(duration.getMax() >= duration.getMin(), JpowerError.Business,
                                "通话时长最大值不能小于最小值");
                    }
                }
                case ROUND -> {
                    RuleDTO.TurnCount round = (RuleDTO.TurnCount) item;
                    JpowerAssert.isTrue(Fc.isNotEmpty(round.getTurns()), JpowerError.Business,
                            "交互轮次规则至少需要一个区间");
                    round.getTurns().forEach(turn -> {
                        JpowerAssert.notNull(turn.getMin(), JpowerError.Business, "轮次区间需要填写最小值");
                        JpowerAssert.isTrue(turn.getMin() >= 0, JpowerError.Business, "轮次最小值不能为负");
                        if (turn.getMax() != null) {
                            JpowerAssert.isTrue(turn.getMax() >= turn.getMin(), JpowerError.Business,
                                    "轮次最大值不能小于最小值");
                        }
                    });
                }
                case TIME -> {
                    RuleDTO.Time time = (RuleDTO.Time) item;
                    JpowerAssert.isTrue(Fc.isNotEmpty(time.getTimeSlots()), JpowerError.Business,
                            "当前时间规则至少需要一个时间区间");
                    time.getTimeSlots().forEach(slot -> {
                        String start = trim(slot.getStart());
                        String end = trim(slot.getEnd());
                        JpowerAssert.notNull(start, JpowerError.Business, "时间区间需要填写开始时间");
                        JpowerAssert.notNull(end, JpowerError.Business, "时间区间需要填写结束时间");
                        JpowerAssert.isTrue(start.matches("^\\d{1,2}:\\d{2}(:\\d{2})?$")
                                        && end.matches("^\\d{1,2}:\\d{2}(:\\d{2})?$"), JpowerError.Business,
                                "时间格式需为 HH:mm 或 HH:mm:ss");
                    });
                }
                case VARIABLE -> {
                    RuleDTO.Variable variable = (RuleDTO.Variable) item;
                    JpowerAssert.notNull(variable.getLogic(), JpowerError.Business, "变量规则需要选择组合逻辑");
                    JpowerAssert.isTrue(Fc.isNotEmpty(variable.getConditions()), JpowerError.Business,
                            "变量规则至少需要一个条件");
                    variable.getConditions().forEach(condition -> {
                        JpowerAssert.notNull(trim(condition.getVariableName()), JpowerError.Business, "变量名不能为空");
                        JpowerAssert.notNull(trim(condition.getOperator()), JpowerError.Business, "操作符不能为空");
                        JpowerAssert.notNull(trim(condition.getVariableValue()), JpowerError.Business, "变量值不能为空");
                    });
                }
                default -> JpowerAssert.isTrue(false, JpowerError.Business, "暂不支持的规则类型：" + item.getType());
            }
        });
    }

    private String trim(String value) {
        return Fc.isBlank(value) ? null : value.trim();
    }
}
