package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.dbs.dao.agent.AgentProfileDao;
import com.itxinfei.callcenter.aster.dbs.dao.agent.mapper.AgentProfileMapper;
import com.itxinfei.callcenter.aster.dbs.dao.agent.mapper.ProfileAdminMapper;
import com.itxinfei.callcenter.aster.dbs.entity.agent.AgentProfileDO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentProfileQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.AgentProfileVO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.ProfilePreviewDTO;
import com.itxinfei.callcenter.aster.pojo.vo.agent.ProfilePreviewVO;
import com.itxinfei.callcenter.aster.service.IAgentProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 用户画像模版 Service 实现
 * <p>
 * 画像的运行期口径：智能体提示词里写 {@code ${用户画像.<模版ID>.<名称>}}，通话时整段替换成模版正文；
 * 模版里的 {@code ${变量ID.字段}} 再由变量取数渲染。{@code name} 是「姓名占位符」，
 * 命中后落到 {@code call_info_profile.name}。所以保存前要保证模版非空、
 * 姓名占位符格式是 {@code ${...}}，否则通话里只会得到空串或原始占位符。
 *
 * @author itxinfei（心飞为你飞）
 */
@Service
@RequiredArgsConstructor
public class AgentProfileServiceImpl extends BaseServiceImpl<AgentProfileMapper, AgentProfileDO>
        implements IAgentProfileService {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("^\\$\\{[^}]+}$");
    /** 模版正文里的占位符 token（不带首尾锚定，find 逐段匹配） */
    private static final Pattern PLACEHOLDER_TOKEN_PATTERN = Pattern.compile("\\$\\{([^}]+)}");
    private static final int MAX_TITLE = 150;
    private static final int MAX_TEMPLATE = 10000;

    private final AgentProfileDao agentProfileDao;
    private final ProfileAdminMapper profileAdminMapper;

    @Override
    public Pg<AgentProfileVO> page(AgentProfileQueryVO query) {
        Pg<AgentProfileDO> source = agentProfileDao.page(query);
        List<AgentProfileVO> list = source.getList().stream().map(this::toVO).toList();
        return Pg.of(source.getTotal(), list);
    }

    @Override
    public AgentProfileVO detail(Long id) {
        return toVO(loadById(id));
    }

    /** 详情出参与内部链路共用：校验存在后返回 DO，避免内部调用被迫吃 VO */
    private AgentProfileDO loadById(Long id) {
        CallcenterAssert.notNull(id, CallcenterError.Business, "画像模版ID不能为空");
        AgentProfileDO profile = getById(id);
        CallcenterAssert.notNull(profile, CallcenterError.Business, "画像模版不存在");
        return profile;
    }

    /** DEC-17：只带白名单字段，基类内部字段不外泄 */
    private AgentProfileVO toVO(AgentProfileDO profile) {
        AgentProfileVO vo = new AgentProfileVO();
        BeanUtils.copyProperties(profile, vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(AgentProfileDO profile) {
        profile.setId(null);
        normalize(profile);
        return save(profile);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(AgentProfileDO profile) {
        CallcenterAssert.notNull(profile.getId(), CallcenterError.Business, "画像模版ID不能为空");
        CallcenterAssert.notNull(getById(profile.getId()), CallcenterError.Business, "画像模版不存在");
        normalize(profile);
        return profileAdminMapper.updateAllFields(profile) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "画像模版不存在");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "画像模版不存在");
        return agentProfileDao.enable(id, enabled);
    }

    @Override
    public ProfilePreviewVO preview(Long id, ProfilePreviewDTO dto) {
        AgentProfileDO profile = loadById(id);
        ProfilePreviewVO vo = new ProfilePreviewVO();
        vo.setTemplate(profile.getTemplate());
        vo.setNamePlaceholder(profile.getName());

        Map<String, Object> variables = Fc.isNull(dto) || Fc.isNull(dto.getVariables()) ? Map.of() : dto.getVariables();
        List<String> placeholders = new ArrayList<>();
        List<String> unresolved = new ArrayList<>();
        StringBuilder rendered = new StringBuilder();
        Matcher matcher = PLACEHOLDER_TOKEN_PATTERN.matcher(StrUtil.blankToDefault(profile.getTemplate(), ""));
        while (matcher.find()) {
            String key = matcher.group(1);
            if (!placeholders.contains(key)) {
                placeholders.add(key);
            }
            Object value = variables.get(key);
            String replacement;
            if (Fc.isNull(value) || Fc.isBlank(String.valueOf(value))) {
                replacement = "无";
                if (!unresolved.contains(key)) {
                    unresolved.add(key);
                }
            } else {
                replacement = String.valueOf(value);
            }
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(rendered);
        vo.setRendered(rendered.toString());
        vo.setPlaceholders(placeholders);
        vo.setUnresolved(unresolved);

        String nameKey = StrUtil.isBlank(profile.getName()) ? "" : profile.getName().trim();
        if (nameKey.startsWith("${") && nameKey.endsWith("}") && nameKey.length() > 3) {
            nameKey = nameKey.substring(2, nameKey.length() - 1);
        }
        Object nameValue = Fc.isBlank(nameKey) ? null : variables.get(nameKey);
        vo.setNameValue(Fc.isNull(nameValue) ? "" : String.valueOf(nameValue));
        return vo;
    }

    /**
     * 画像保存前统一校验
     *
     * @param profile 模版配置
     */
    private void normalize(AgentProfileDO profile) {
        profile.setTitle(StrUtil.trim(profile.getTitle()));
        CallcenterAssert.notEmpty(profile.getTitle(), CallcenterError.Business, "画像标题不能为空");
        CallcenterAssert.isTrue(profile.getTitle().length() <= MAX_TITLE, CallcenterError.Business,
                "画像标题不能超过 " + MAX_TITLE + " 个字符");

        String template = StrUtil.trim(profile.getTemplate());
        CallcenterAssert.notEmpty(template, CallcenterError.Business,
                "画像模版正文不能为空，否则提示词里的画像占位符会被替换成空串");
        CallcenterAssert.isTrue(template.length() <= MAX_TEMPLATE, CallcenterError.Business,
                "画像模版正文不能超过 " + MAX_TEMPLATE + " 个字符");
        profile.setTemplate(template);

        String name = StrUtil.trim(profile.getName());
        if (Fc.isNotBlank(name)) {
            CallcenterAssert.isTrue(PLACEHOLDER_PATTERN.matcher(name).matches(), CallcenterError.Business,
                    "姓名占位符必须写成 ${...}，例如 ${变量ID.姓名} 或 ${phone}");
        }
        profile.setName(name);

        if (Fc.isNull(profile.getEnabled())) {
            profile.setEnabled(true);
        }
    }
}
