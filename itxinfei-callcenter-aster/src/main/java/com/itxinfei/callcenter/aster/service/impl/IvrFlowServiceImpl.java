package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.constants.CallRouteProcessEnum;
import com.itxinfei.callcenter.aster.constants.CallRouteTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.ivr.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.CallRouteDO;
import com.itxinfei.callcenter.aster.pojo.vo.ivr.IvrFlowDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.ivr.IvrFlowPageVO;
import com.itxinfei.callcenter.aster.pojo.vo.ivr.IvrFlowQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.ivr.IvrFlowSaveVO;
import com.itxinfei.callcenter.aster.service.IIvrFlowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * IVR 流程编排服务实现
 * <p>
 * 管理端只负责路由基础字段与流程 JSON 的保存、校验，运行期仍由
 * {@code ProcessServiceImpl#findCompleteFlow} 读取 flow 并交给 NodeState 调度。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IvrFlowServiceImpl implements IIvrFlowService {

    /** 路由编码允许字母、数字、下划线和短横线 */
    private static final Pattern ROUTE_CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{2,30}$");
    /** 单条流程最大节点数，防止超大 JSON 拖慢运行期解析 */
    private static final int MAX_NODE_COUNT = 200;
    /** 节点编码最大长度 */
    private static final int MAX_NODE_CODE_LENGTH = 64;
    /** 正则最大长度，与 ivr_call_route.calling_reg/called_reg 列宽一致 */
    private static final int MAX_REG_LENGTH = 10;
    /** 结束哨兵，不是真实节点 */
    private static final String END_NODE = "end";
    /** 允许的节点类型，与 UserIntent.Node 的 JsonSubTypes 保持一致 */
    private static final Set<String> NODE_TYPES = Set.of(
            "start", "answer", "condition", "service", "received", "script", "transfer",
            "maxKB", "variable-assign", "say", "sentiment", "childNodes", "intention",
            "extract", "hangup", "sms"
    );
    /** 分支节点本身不要求 nextNode，由内部条件/意图/结果分支给出 */
    private static final Set<String> BRANCH_TYPES = Set.of(
            "condition", "intention", "transfer", "sentiment"
    );
    /** 列表只查基础字段，不把 longtext 流程拖进分页 */
    private static final String PAGE_SELECT = "id, route_code, route_name, calling_reg, called_reg, "
            + "process, priority, status, type, update_time";

    private final CallRouteDao callRouteDao;
    private final ObjectMapper objectMapper;

    @Override
    public Pg<IvrFlowPageVO> page(IvrFlowQueryVO query) {
        QueryWrapper wrapper = QueryWrapper.create()
                .select(PAGE_SELECT)
                .from(CallRouteDO.class);
        if (Fc.isNotBlank(query.getRouteCode())) {
            wrapper.where(CallRouteDO::getRouteCode).like(query.getRouteCode().trim());
        }
        if (Fc.isNotBlank(query.getRouteName())) {
            wrapper.and(CallRouteDO::getRouteName).like(query.getRouteName().trim());
        }
        if (query.getProcess() != null) {
            wrapper.and(CallRouteDO::getProcess).eq(query.getProcess());
        }
        if (query.getType() != null) {
            wrapper.and(CallRouteDO::getType).eq(query.getType());
        }
        if (query.getStatus() != null) {
            wrapper.and(CallRouteDO::getStatus).eq(query.getStatus());
        }
        wrapper.orderBy("priority desc, update_time desc");
        return callRouteDao.pgAs(wrapper, IvrFlowPageVO.class);
    }

    @Override
    public IvrFlowDetailVO detail(Long id) {
        CallRouteDO route = requireRoute(id);
        IvrFlowDetailVO detailVO = BeanUtil.copyProperties(route, IvrFlowDetailVO.class, "flow");
        String flowText = callRouteDao.getMapper().selectFlowText(id);
        detailVO.setFlow(parseFlow(flowText));
        return detailVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(IvrFlowSaveVO saveVO) {
        validateRoute(saveVO, null);
        String flowText = validateFlow(saveVO.getFlow());
        CallRouteDO route = new CallRouteDO();
        copyMeta(saveVO, route);
        route.setStatus(saveVO.getStatus() == null || saveVO.getStatus());
        route.setProcess(saveVO.getProcess());
        route.setType(saveVO.getType() == null ? CallRouteTypeEnum.MAIN.getValue() : saveVO.getType());
        CallcenterAssert.isTrue(callRouteDao.save(route), CallcenterError.Business, "流程路由创建失败");
        callRouteDao.getMapper().updateFlowText(route.getId(), flowText);
        return route.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(IvrFlowSaveVO saveVO) {
        CallcenterAssert.notNull(saveVO.getId(), CallcenterError.Business, "路由ID不能为空");
        requireRoute(saveVO.getId());
        validateRoute(saveVO, saveVO.getId());
        String flowText = validateFlow(saveVO.getFlow());
        CallRouteDO route = new CallRouteDO();
        route.setId(saveVO.getId());
        copyMeta(saveVO, route);
        route.setStatus(saveVO.getStatus() == null || saveVO.getStatus());
        route.setProcess(saveVO.getProcess());
        route.setType(saveVO.getType() == null ? CallRouteTypeEnum.MAIN.getValue() : saveVO.getType());
        int updated = callRouteDao.getMapper().updateMeta(route);
        CallcenterAssert.isTrue(updated > 0, CallcenterError.Business, "流程路由已不存在");
        callRouteDao.getMapper().updateFlowText(saveVO.getId(), flowText);
        return true;
    }

    @Override
    public boolean changeStatus(Long id, Boolean status) {
        CallcenterAssert.notNull(status, CallcenterError.Business, "启停状态不能为空");
        CallRouteDO route = requireRoute(id);
        route.setStatus(status);
        return callRouteDao.updateById(route);
    }

    @Override
    public boolean delete(Long id) {
        requireRoute(id);
        return callRouteDao.removeById(id);
    }

    /**
     * 校验路由基础字段
     *
     * @param saveVO 保存参数
     * @param editId 编辑时的路由ID，新建传 null
     */
    private void validateRoute(IvrFlowSaveVO saveVO, Long editId) {
        String routeCode = StrUtil.trim(saveVO.getRouteCode());
        String routeName = StrUtil.trim(saveVO.getRouteName());
        CallcenterAssert.isTrue(StrUtil.isNotBlank(routeCode), CallcenterError.Business, "路由编码不能为空");
        CallcenterAssert.isTrue(StrUtil.isNotBlank(routeName), CallcenterError.Business, "路由名称不能为空");
        CallcenterAssert.isTrue(ROUTE_CODE_PATTERN.matcher(routeCode).matches(), CallcenterError.Business,
                "路由编码只能包含字母、数字、下划线或短横线，长度 2-30");
        CallcenterAssert.isTrue(routeName.length() <= 30, CallcenterError.Business, "路由名称不能超过 30 个字符");
        CallcenterAssert.notNull(saveVO.getProcess(), CallcenterError.Business, "流程类型不能为空");
        CallcenterAssert.isTrue(CallRouteProcessEnum.valueOf(saveVO.getProcess()) != null, CallcenterError.Business,
                "流程类型只能是 1 呼入或 2 呼出");
        if (saveVO.getType() != null) {
            CallcenterAssert.isTrue(CallRouteTypeEnum.valueOf(saveVO.getType()) != null, CallcenterError.Business,
                    "配置类型只能是 1 主流程或 2 子流程");
        }
        int priority = saveVO.getPriority() == null ? 0 : saveVO.getPriority();
        CallcenterAssert.isTrue(priority >= 0 && priority <= 10, CallcenterError.Business, "优先级范围 0-10");
        validateReg(saveVO.getCallingReg(), "主叫正则");
        validateReg(saveVO.getCalledReg(), "被叫正则");
        CallRouteDO exists = callRouteDao.getOneByField(CallRouteDO::getRouteCode, routeCode);
        CallcenterAssert.isTrue(exists == null || exists.getId().equals(editId), CallcenterError.Business,
                "路由编码已存在");
        saveVO.setRouteCode(routeCode);
        saveVO.setRouteName(routeName);
        saveVO.setCallingReg(StrUtil.trimToNull(saveVO.getCallingReg()));
        saveVO.setCalledReg(StrUtil.trimToNull(saveVO.getCalledReg()));
    }

    /**
     * 校验并序列化流程 JSON
     *
     * @param flow 节点数组
     * @return 可入库的 JSON 文本
     */
    private String validateFlow(JsonNode flow) {
        CallcenterAssert.isTrue(flow != null && flow.isArray(), CallcenterError.Business, "流程节点必须是数组");
        CallcenterAssert.isTrue(flow.size() >= 2, CallcenterError.Business, "流程至少需要开始节点和一个业务节点");
        CallcenterAssert.isTrue(flow.size() <= MAX_NODE_COUNT, CallcenterError.Business,
                "流程节点不能超过 " + MAX_NODE_COUNT + " 个");
        Set<String> codes = new HashSet<>();
        List<String> refs = new ArrayList<>();
        Map<String, List<String>> edges = new HashMap<>();
        int startCount = 0;
        for (JsonNode node : flow) {
            String code = text(node, "code");
            String name = text(node, "name");
            String type = text(node, "type");
            CallcenterAssert.isTrue(StrUtil.isNotBlank(code), CallcenterError.Business, "节点编码不能为空");
            CallcenterAssert.isTrue(StrUtil.isNotBlank(name), CallcenterError.Business, "节点名称不能为空");
            CallcenterAssert.isTrue(code.length() <= MAX_NODE_CODE_LENGTH, CallcenterError.Business,
                    "节点编码不能超过 " + MAX_NODE_CODE_LENGTH + " 个字符：" + code);
            CallcenterAssert.isTrue(NODE_TYPES.contains(type), CallcenterError.Business,
                    "节点 " + name + " 的类型不支持：" + type);
            CallcenterAssert.isTrue(codes.add(code), CallcenterError.Business, "节点编码重复：" + code);
            if ("start".equals(type)) {
                startCount++;
                CallcenterAssert.isTrue(StrUtil.isNotBlank(text(node, "nextNode")), CallcenterError.Business,
                        "开始节点必须指定下一节点");
            }
            collectRefs(node, refs);
            edges.put(code, collectTargets(node));
        }
        CallcenterAssert.isTrue(startCount == 1, CallcenterError.Business, "流程必须且只能有一个开始节点");
        for (String ref : refs) {
            CallcenterAssert.isTrue(END_NODE.equals(ref) || codes.contains(ref), CallcenterError.Business,
                    "节点指向了不存在的下一节点：" + ref);
        }
        assertNoCycle(edges);
        return flow.toString();
    }

    /**
     * 校验流程有向图不成环。
     * <p>
     * 运行期 {@code NodeState.proceed} 是 while 循环且没有步数上限，一旦流程成环（且环内不触发挂断）
     * 就会无限调度、持续占用 AGI 通道，因此必须在配置保存阶段拦住（2026-12-14 D-T14-01）。
     *
     * @param edges 节点编码 -> 该节点所有出口目标（含各分支内的 nextNode）
     */
    private void assertNoCycle(Map<String, List<String>> edges) {
        Set<String> done = new HashSet<>();
        List<String> path = new ArrayList<>();
        for (String code : edges.keySet()) {
            if (done.contains(code)) {
                continue;
            }
            String cycle = dfsCycle(code, edges, done, path);
            CallcenterAssert.isTrue(cycle == null, CallcenterError.Business, "流程存在环路：" + cycle);
        }
    }

    /**
     * 深度优先判环，命中环时返回形如 {@code a -> b -> a} 的描述，无环返回 null。
     *
     * @param code  当前节点编码
     * @param edges 出口图
     * @param done  已确认无环的节点
     * @param path  当前递归路径（回溯用）
     * @return 环描述或 null
     */
    private String dfsCycle(String code, Map<String, List<String>> edges, Set<String> done, List<String> path) {
        int index = path.indexOf(code);
        if (index >= 0) {
            List<String> cycle = new ArrayList<>(path.subList(index, path.size()));
            cycle.add(code);
            return String.join(" -> ", cycle);
        }
        if (done.contains(code)) {
            return null;
        }
        path.add(code);
        for (String target : edges.getOrDefault(code, List.of())) {
            String cycle = dfsCycle(target, edges, done, path);
            if (cycle != null) {
                return cycle;
            }
        }
        path.remove(path.size() - 1);
        done.add(code);
        return null;
    }

    /**
     * 收集单个节点的全部出口目标，用于建图判环（与 {@link #collectRefs} 覆盖同一批字段）
     *
     * @param node 节点
     * @return 出口目标编码列表，结束哨兵 end 不计入
     */
    private List<String> collectTargets(JsonNode node) {
        List<String> targets = new ArrayList<>();
        addTarget(targets, text(node, "nextNode"));
        collectArrayTargets(node, "conditions", targets);
        collectArrayTargets(node, "intents", targets);
        collectObjectTarget(node, "through", targets);
        collectObjectTarget(node, "unThrough", targets);
        collectObjectTarget(node, "front", targets);
        collectObjectTarget(node, "negative", targets);
        collectObjectTarget(node, "neuter", targets);
        return targets;
    }

    private void collectArrayTargets(JsonNode node, String field, List<String> targets) {
        JsonNode array = node.get(field);
        if (array == null || !array.isArray()) {
            return;
        }
        for (JsonNode child : array) {
            addTarget(targets, text(child, "nextNode"));
        }
    }

    private void collectObjectTarget(JsonNode node, String field, List<String> targets) {
        JsonNode child = node.get(field);
        if (child != null && child.isObject()) {
            addTarget(targets, text(child, "nextNode"));
        }
    }

    private void addTarget(List<String> targets, String ref) {
        if (StrUtil.isNotBlank(ref) && !END_NODE.equals(ref)) {
            targets.add(ref.trim());
        }
    }

    /**
     * 收集节点里所有 nextNode，覆盖条件、意图、转接、情绪等分支结构
     *
     * @param node 节点
     * @param refs nextNode 收集器
     */
    private void collectRefs(JsonNode node, List<String> refs) {
        addRef(node, "nextNode", refs);
        collectArrayRefs(node, "conditions", refs);
        collectArrayRefs(node, "intents", refs);
        collectObjectRef(node, "through", refs);
        collectObjectRef(node, "unThrough", refs);
        collectObjectRef(node, "front", refs);
        collectObjectRef(node, "negative", refs);
        collectObjectRef(node, "neuter", refs);
        String type = text(node, "type");
        if (!BRANCH_TYPES.contains(type) && !"start".equals(type)) {
            CallcenterAssert.isTrue(StrUtil.isNotBlank(text(node, "nextNode")), CallcenterError.Business,
                    "节点 " + text(node, "name") + " 必须指定下一节点");
        }
    }

    private void collectArrayRefs(JsonNode node, String field, List<String> refs) {
        JsonNode array = node.get(field);
        if (array == null || !array.isArray()) {
            return;
        }
        for (JsonNode child : array) {
            addRef(child, "nextNode", refs);
        }
    }

    private void collectObjectRef(JsonNode node, String field, List<String> refs) {
        JsonNode child = node.get(field);
        if (child != null && child.isObject()) {
            addRef(child, "nextNode", refs);
        }
    }

    private void addRef(JsonNode node, String field, List<String> refs) {
        String ref = text(node, field);
        if (StrUtil.isNotBlank(ref)) {
            refs.add(ref.trim());
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private void validateReg(String reg, String label) {
        String value = StrUtil.trimToNull(reg);
        if (value == null) {
            return;
        }
        CallcenterAssert.isTrue(value.length() <= MAX_REG_LENGTH, CallcenterError.Business,
                label + "不能超过 " + MAX_REG_LENGTH + " 个字符");
        try {
            Pattern.compile(value);
        } catch (PatternSyntaxException exception) {
            CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business, label + "不是合法的正则表达式");
        }
    }

    private JsonNode parseFlow(String flowText) {
        if (StrUtil.isBlank(flowText)) {
            return objectMapper.createArrayNode();
        }
        try {
            return objectMapper.readTree(flowText);
        } catch (Exception exception) {
            log.warn("IVR 流程 JSON 解析失败：{}", exception.getMessage());
            CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business, "流程配置损坏，无法读取");
            return objectMapper.createArrayNode();
        }
    }

    private CallRouteDO requireRoute(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "路由ID不能为空");
        CallRouteDO route = callRouteDao.getById(id);
        CallcenterAssert.notNull(route, CallcenterError.Business, "流程路由不存在或已删除");
        return route;
    }

    private void copyMeta(IvrFlowSaveVO saveVO, CallRouteDO route) {
        route.setRouteCode(saveVO.getRouteCode());
        route.setRouteName(saveVO.getRouteName());
        route.setCallingReg(saveVO.getCallingReg());
        route.setCalledReg(saveVO.getCalledReg());
        route.setPriority(saveVO.getPriority() == null ? 0 : saveVO.getPriority());
    }
}
