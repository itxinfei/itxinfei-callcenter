package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.mybatisflex.core.update.UpdateWrapper;
import com.itxinfei.callcenter.aster.constants.MethodEnum;
import com.itxinfei.callcenter.aster.constants.VariableNameEnum;
import com.itxinfei.callcenter.aster.constants.VariableTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.agent.CallAgentDao;
import com.itxinfei.callcenter.aster.dbs.dao.variable.CallVariableDao;
import com.itxinfei.callcenter.aster.dbs.dao.variable.mapper.VariableAdminMapper;
import com.itxinfei.callcenter.aster.dbs.dao.variable.mapper.VariableMapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentDO;
import com.itxinfei.callcenter.aster.dbs.entity.variable.VariableDO;
import com.itxinfei.callcenter.aster.pojo.dto.VariableInfoDTO;
import com.itxinfei.callcenter.aster.pojo.vo.variable.AgentVariableQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.variable.VariableListVO;
import com.itxinfei.callcenter.aster.pojo.vo.variable.VariableSelectVO;
import com.itxinfei.callcenter.aster.pojo.vo.variable.VariableVO;
import com.itxinfei.callcenter.aster.service.IVariableService;
import com.itxinfei.callcenter.aster.support.crypto.SecretCipher;
import com.itxinfei.callcenter.aster.utils.VariableUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiSupport;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.ChainMap;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;


/**
 * 智能体变量 Service 实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VariableServiceImpl extends BaseServiceImpl<VariableMapper, VariableDO> implements IVariableService {

    private final CallVariableDao callVariableDao;
    private final CallAgentDao agentDao;
    private final VariableAdminMapper variableAdminMapper;

    private static final Pattern HTTP_URL_PATTERN = Pattern.compile("^https?://[^\\s]+$", Pattern.CASE_INSENSITIVE);
    private static final int MAX_NAME = 30;
    private static final int MAX_URL = 599;

    private static final List<Map<String, String>> BASE_OPTIONS = List.of(
            ChainMap.<String, String>create().put("label", "用户号码").put("value", "phone").map(),
            ChainMap.<String, String>create().put("label", "呼叫类型").put("value", "callType").map(),
            ChainMap.<String, String>create().put("label", "通话ID").put("value", "callId").map(),
            ChainMap.<String, String>create().put("label", "智能体ID").put("value", "agentId").map()
            );

    @Override
    public Pg<VariableListVO> page(AgentVariableQueryVO query) {
        return callVariableDao.page(query);
    }

    @Override
    public VariableVO detail(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "变量ID不能为空");
        VariableDO variable = getById(id);
        CallcenterAssert.notNull(variable, CallcenterError.Business, "变量不存在");
        return toVO(variable);
    }

    /**
     * DEC-17：只带白名单字段，基类内部字段不外泄；headers/forms 的值按掩码回显（键保留）。
     * <p>掩码与第一批模型 apiKey 同口径：保留头 3 位 + 尾 4 位。提交内容仍是掩码值即视为未修改。</p>
     */
    private VariableVO toVO(VariableDO variable) {
        VariableVO vo = new VariableVO();
        BeanUtils.copyProperties(variable, vo);
        vo.setHeaders(maskStringValues(variable.getHeaders()));
        vo.setForms(maskObjectValues(variable.getForms()));
        return vo;
    }

    private Map<String, String> maskStringValues(Map<String, String> source) {
        if (source == null) {
            return null;
        }
        Map<String, String> masked = new LinkedHashMap<>();
        source.forEach((key, value) -> masked.put(key, SecretCipher.mask(value)));
        return masked;
    }

    private Map<String, Object> maskObjectValues(Map<String, Object> source) {
        if (source == null) {
            return null;
        }
        Map<String, Object> masked = new LinkedHashMap<>();
        source.forEach((key, value) -> masked.put(key, SecretCipher.mask(value == null ? null : String.valueOf(value))));
        return masked;
    }

    /** 提交的请求头与库内原文逐项掩码后一致 → 判定为「没改」，保存时沿用库内原值 */
    private boolean isMaskedStringCopy(Map<String, String> original, Map<String, String> submitted) {
        if (original == null || submitted == null || original.size() != submitted.size()) {
            return false;
        }
        for (Map.Entry<String, String> entry : original.entrySet()) {
            String value = submitted.get(entry.getKey());
            if (value == null || !value.equals(SecretCipher.mask(entry.getValue()))) {
                return false;
            }
        }
        return true;
    }

    /** 同上，用于值为任意 JSON 类型的请求参数 */
    private boolean isMaskedObjectCopy(Map<String, Object> original, Map<String, Object> submitted) {
        if (original == null || submitted == null || original.size() != submitted.size()) {
            return false;
        }
        for (Map.Entry<String, Object> entry : original.entrySet()) {
            Object value = submitted.get(entry.getKey());
            if (value == null || !String.valueOf(value).equals(
                    SecretCipher.mask(entry.getValue() == null ? null : String.valueOf(entry.getValue())))) {
                return false;
            }
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(VariableDO variable) {
        variable.setId(null);
        normalize(variable);
        return save(variable);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(VariableDO variable) {
        CallcenterAssert.notNull(variable.getId(), CallcenterError.Business, "变量ID不能为空");
        VariableDO existing = getById(variable.getId());
        CallcenterAssert.notNull(existing, CallcenterError.Business, "变量不存在");
        // 掩码回显保护：提交值与库内原文的掩码逐项一致时，视为用户没有修改，沿用原值
        if (isMaskedStringCopy(existing.getHeaders(), variable.getHeaders())) {
            variable.setHeaders(existing.getHeaders());
        }
        if (isMaskedObjectCopy(existing.getForms(), variable.getForms())) {
            variable.setForms(existing.getForms());
        }
        normalize(variable);
        return variableAdminMapper.updateAllFields(variable,
                JSONUtil.toJsonStr(variable.getHeaders()),
                JSONUtil.toJsonStr(variable.getForms()),
                JSONUtil.toJsonStr(variable.getVariableInfo())) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "变量不存在");
        return removeById(id);
    }

    /**
     * 变量保存前的统一校验
     * <p>
     * 口径对齐运行期 {@code VariableUtil.fetchVariable}：接口地址、请求方式、JSON 路径与类型
     * 只要有一项不合法，通话里就会静默失败并替换成「无」，所以必须在管理端拦住。
     *
     * @param variable 变量配置
     */
    private void normalize(VariableDO variable) {
        variable.setName(StrUtil.trim(variable.getName()));
        CallcenterAssert.notEmpty(variable.getName(), CallcenterError.Business, "变量名称不能为空");
        CallcenterAssert.isTrue(variable.getName().length() <= MAX_NAME, CallcenterError.Business,
                "变量名称不能超过 " + MAX_NAME + " 个字符");

        variable.setUrl(StrUtil.trim(variable.getUrl()));
        CallcenterAssert.notEmpty(variable.getUrl(), CallcenterError.Business, "接口地址不能为空");
        CallcenterAssert.isTrue(variable.getUrl().length() <= MAX_URL, CallcenterError.Business,
                "接口地址不能超过 " + MAX_URL + " 个字符");
        CallcenterAssert.isTrue(HTTP_URL_PATTERN.matcher(variable.getUrl()).matches(), CallcenterError.Business,
                "接口地址必须是 http(s) 地址，例如 https://api.example.com/user");

        String method = StrUtil.blankToDefault(StrUtil.trim(variable.getMethod()), MethodEnum.GET.name()).toUpperCase();
        CallcenterAssert.isTrue(StrUtil.equalsAny(method, MethodEnum.GET.name(), MethodEnum.POST.name(),
                        MethodEnum.PUT.name(), MethodEnum.DELETE.name(), MethodEnum.PATCH.name(),
                        MethodEnum.HEAD.name(), MethodEnum.OPTIONS.name()),
                CallcenterError.Business, "请求方式只支持 GET/POST/PUT/DELETE/PATCH/HEAD/OPTIONS");
        variable.setMethod(method);

        if (Fc.isNull(variable.getHeaders())) {
            variable.setHeaders(new HashMap<>());
        }
        variable.getHeaders().forEach((key, value) -> {
            CallcenterAssert.isTrue(Fc.isNotBlank(key), CallcenterError.Business, "请求头名称不能为空");
            CallcenterAssert.isTrue(key.length() <= 100, CallcenterError.Business,
                    "请求头名称不能超过 100 个字符：" + key);
        });

        if (Fc.isNull(variable.getForms())) {
            variable.setForms(new HashMap<>());
        }

        CallcenterAssert.notEmpty(variable.getVariableInfo(), CallcenterError.Business,
                "至少要定义一个变量字段，否则运行期取不到值");
        variable.getVariableInfo().forEach(info -> {
            info.setLabel(StrUtil.trim(info.getLabel()));
            info.setValue(StrUtil.trim(info.getValue()));
            CallcenterAssert.notEmpty(info.getLabel(), CallcenterError.Business, "变量字段的标签不能为空");
            CallcenterAssert.isTrue(info.getLabel().length() <= 50, CallcenterError.Business,
                    "变量字段标签不能超过 50 个字符：" + info.getLabel());
            CallcenterAssert.notEmpty(info.getValue(), CallcenterError.Business,
                    "变量字段「" + info.getLabel() + "」的 JSON 路径不能为空，例如 data.name");
            CallcenterAssert.notNull(VariableTypeEnum.of(info.getType()), CallcenterError.Business,
                    "变量字段「" + info.getLabel() + "」的类型只支持 string/number/date/datetime");
            info.setType(VariableTypeEnum.of(info.getType()).getValue());
        });

        if (Fc.isNull(variable.getStatus())) {
            variable.setStatus(false);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleStatus(Long id, Boolean enabled) {
        VariableDO variable = getById(id);
        CallcenterAssert.notNull(variable, CallcenterError.NotFind, "变量");
        return callVariableDao.update(UpdateWrapper.of(VariableDO.class)
                        .set(VariableDO::getStatus, enabled).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(VariableDO::getId, id));
    }

    @Override
    public Pg<VariableListVO> page(Map<String, Object> map) {
        return callVariableDao.pageListVO(map);
    }

    @Override
    public List<VariableSelectVO> dropdown() {
        return callVariableDao.selectByEnable();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setVariableInfo(Long id, List<VariableInfoDTO> variableInfo) {
        VariableDO variable = getById(id);
        CallcenterAssert.notNull(variable, CallcenterError.NotFind, "变量");
        return callVariableDao.update(UpdateWrapper.of(VariableDO.class)
                        .set(VariableDO::getVariableInfo, variableInfo).toEntity(),
                Wrappers.getQueryWrapper()
                        .eq(VariableDO::getId, id));
    }

    private Set<String> getAgentVariableIds(AgentDO agent) {
        return Stream.of(StringUtil.subBetweenAll(agent.getInstructions(), "${", "}"),
                        StringUtil.subBetweenAll(agent.getGreeting(), "${", "}"),
                        StringUtil.subBetweenAll(agent.getIdleHangupText(), "${", "}"))
                .flatMap(Stream::of).filter(Fc::isNotBlank).map(placeholder -> {
                    return StringUtil.split(placeholder, StringPool.DOT).get(0);
                }).collect(Collectors.toSet());
    }

    @Override
    public Map<String, Object> getBaseVariables(AgiSupport support) {
        return ChainMap.<String, Object>create()
                .put("phone", support.getPhone())
                .put("callId", support.getUniqueId())
                .put("agentId", support.getVariable(VariableNameEnum.AGENT_ID.getName()))
                .put("callType", Fc.toInt(support.getCallType()))
                .build();
    }

    @Override
    public List<Map<String, String>> getBaseVariablesList() {
        return BASE_OPTIONS;
    }


    @Override
    public Map<String, Object> resolve(AgentDO agent, AgiSupport support) {
        Set<String> variableIds = getAgentVariableIds(agent);

        // 内置占位符仅保留有值的，ConcurrentHashMap 不支持 null
        Map<String, Object> result = new ConcurrentHashMap<>(getBaseVariables(support));

        if (Fc.isEmpty(variableIds)) {
            return result;
        }

        List<VariableDO> variables = callVariableDao.listByIds(variableIds);


        if (Fc.isEmpty(variables)) {
            return result;
        }

        List<CompletableFuture<Map<String, Object>>> futures = variables.stream()
                .map(variable -> CompletableFuture.supplyAsync(() -> VariableUtil.fetchVariable(variable, result))
                        .orTimeout(VariableUtil.HTTP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                        .exceptionally(ex -> {
                            if (ex instanceof TimeoutException) {
                                log.warn("[Variable] 第三方接口请求超时, 变量={}", variable.getName());
                            } else {
                                log.error("[Variable] 获取变量数据异常, 变量={}, 原因==>>{}", variable.getName(), ExceptionUtil.stacktraceToString(ex));
                            }
                            return Map.of(); // 返回空Map，不影响结果
                        }))
                .toList();

        futures.forEach(f -> f.join().forEach((k, v) -> {
            if (k != null && v != null) {
                result.put(k, v);
            }
        }));

        // 未取到值的变量统一填充为“无”，key 与 fetchVariable 保持一致（变量ID.label），避免占位符被原样播报
        variables.stream()
                .filter(variable -> Fc.isNotEmpty(variable.getVariableInfo()))
                .forEach(variable -> variable.getVariableInfo()
                        .forEach(info -> result.putIfAbsent(variable.getId() + "." + info.getLabel(), VariableUtil.DEFAULT_VALUE)));
        return result;
    }

    @Override
    public List<Map<String, String>> getVarByAgentId(Long agentId) {
        AgentDO agent = agentDao.getById(agentId);
        if (Fc.isNull(agent)) {
            return List.of();
        }

        Set<String> variableIds = getAgentVariableIds(agent);

        if (Fc.isNotEmpty(variableIds)) {
            List<VariableDO> variables = callVariableDao.listByIds(variableIds);

            return variables.stream()
                    .filter(variable -> Fc.isNotEmpty(variable.getVariableInfo()))
                    .flatMap(variable -> variable.getVariableInfo().stream()
                            .map(info -> ChainMap.<String, String>create()
                                    .put("label", variable.getName() + "->" + info.getLabel())
                                    .put("value", variable.getId() + "." + info.getLabel())
                                    .map()))
                    .toList();

        }

        return List.of();
    }

}
