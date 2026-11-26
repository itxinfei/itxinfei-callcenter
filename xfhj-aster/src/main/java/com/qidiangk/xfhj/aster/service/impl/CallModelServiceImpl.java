package com.qidiangk.xfhj.aster.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.dao.agent.CallAgentDao;
import com.qidiangk.xfhj.aster.dbs.dao.model.CallModelDao;
import com.qidiangk.xfhj.aster.dbs.dao.model.ModelVoiceDao;
import com.qidiangk.xfhj.aster.dbs.dao.model.mapper.ModelMapper;
import com.qidiangk.xfhj.aster.dbs.entity.agent.AgentDO;
import com.qidiangk.xfhj.aster.dbs.entity.model.ModelDO;
import com.qidiangk.xfhj.aster.dbs.entity.model.ModelVoiceDO;
import com.qidiangk.xfhj.aster.pojo.vo.SelectCodeVo;
import com.qidiangk.xfhj.aster.pojo.vo.model.CallModelListVO;
import com.qidiangk.xfhj.aster.pojo.vo.model.ModelProbeVO;
import com.qidiangk.xfhj.aster.pojo.vo.model.ModelQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.model.ModelVoiceQueryVO;
import com.qidiangk.xfhj.aster.service.ICallModelService;
import com.qidiangk.xfhj.aster.support.crypto.SecretCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 模型配置 Service 实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallModelServiceImpl extends BaseServiceImpl<ModelMapper, ModelDO> implements ICallModelService {

    private final CallModelDao callModelDao;
    private final CallAgentDao callAgentDao;
    private final ModelVoiceDao modelVoiceDao;

    /** 探测输出用的时间格式 */
    private static final DateTimeFormatter PROBE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 建连超时，探针是页面按钮触发的短操作，不能拖太久 */
    private static final int PROBE_CONNECT_TIMEOUT_MS = 3000;

    @Override
    public Pg<CallModelListVO> page(ModelQueryVO query) {
        return callModelDao.pageListVO(query);
    }

    @Override
    public ModelDO detail(Long id) {
        JpowerAssert.notNull(id, JpowerError.Business, "模型ID不能为空");
        ModelDO model = getById(id);
        JpowerAssert.notNull(model, JpowerError.Business, "模型不存在");
        // 详情不回显明文 Key，只给掩码；前端编辑时留空即表示不修改
        model.setApiKey(SecretCipher.mask(model.getApiKey()));
        return model;
    }

    @Override
    public ModelProbeVO probe(Long id) {
        JpowerAssert.notNull(id, JpowerError.Business, "模型ID不能为空");
        ModelDO model = getById(id);
        JpowerAssert.notNull(model, JpowerError.Business, "模型不存在");

        ModelProbeVO vo = new ModelProbeVO();
        vo.setId(model.getId());
        vo.setName(model.getName());
        vo.setUrl(model.getUrl());
        vo.setCheckedAt(LocalDateTime.now().format(PROBE_TIME_FORMAT));
        vo.setDnsMillis(-1L);
        vo.setConnectMillis(-1L);

        URI uri;
        try {
            uri = URI.create(Fc.isBlank(model.getUrl()) ? "" : model.getUrl().trim());
        } catch (IllegalArgumentException e) {
            vo.setReachable(false);
            vo.setMessage("地址格式不合法：" + e.getMessage());
            return vo;
        }
        String host = uri.getHost();
        if (Fc.isBlank(host)) {
            vo.setReachable(false);
            vo.setMessage("地址缺少主机名，请填写完整地址，如 wss://host/path");
            return vo;
        }
        int port = uri.getPort() > 0 ? uri.getPort() : defaultPort(uri.getScheme());
        vo.setHost(host);
        vo.setPort(port);

        long dnsStart = System.nanoTime();
        InetAddress address;
        try {
            address = InetAddress.getByName(host);
        } catch (UnknownHostException e) {
            vo.setReachable(false);
            vo.setDnsMillis(elapsedMillis(dnsStart));
            vo.setMessage("域名解析失败：" + host);
            return vo;
        }
        vo.setDnsMillis(elapsedMillis(dnsStart));

        long connectStart = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(address, port), PROBE_CONNECT_TIMEOUT_MS);
            vo.setConnectMillis(elapsedMillis(connectStart));
            vo.setReachable(true);
            vo.setMessage("TCP 可达（" + address.getHostAddress() + ":" + port + "），仅验证网络连通，未校验 Key 与模型名");
        } catch (IOException e) {
            vo.setConnectMillis(elapsedMillis(connectStart));
            vo.setReachable(false);
            String reason = e.getClass().getSimpleName();
            if (!Fc.isBlank(e.getMessage())) {
                reason += "：" + e.getMessage();
            }
            vo.setMessage("TCP 建连失败（" + host + ":" + port + "，" + PROBE_CONNECT_TIMEOUT_MS / 1000 + "s 超时）：" + reason);
        }
        return vo;
    }

    private int defaultPort(String scheme) {
        if (Fc.isBlank(scheme)) {
            return 80;
        }
        return switch (scheme.trim().toLowerCase()) {
            case "https", "wss" -> 443;
            default -> 80;
        };
    }

    private long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(ModelDO model) {
        model.setId(null);
        normalize(model);
        JpowerAssert.isTrue(!Fc.isBlank(model.getApiKey()), JpowerError.Business, "模型KEY不能为空");
        checkUnique(model.getName(), null);
        return save(model);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(ModelDO model) {
        JpowerAssert.notNull(model.getId(), JpowerError.Business, "模型ID不能为空");
        ModelDO existing = getById(model.getId());
        JpowerAssert.notNull(existing, JpowerError.Business, "模型不存在");
        normalize(model);
        // 编辑时 Key 留空表示沿用原值，updateById 会跳过 null 字段
        if (Fc.isBlank(model.getApiKey())) {
            model.setApiKey(null);
        }
        checkUnique(model.getName(), model.getId());
        return updateById(model);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        ModelDO existing = getById(id);
        JpowerAssert.notNull(existing, JpowerError.Business, "模型不存在");

        List<AgentDO> agents = callAgentDao.list(Wrappers.getQueryWrapper().eq(AgentDO::getModelId, id));
        JpowerAssert.isTrue(agents.isEmpty(), JpowerError.Business,
                "还有 " + agents.size() + " 个智能体在使用该模型，请先调整智能体模型");

        List<ModelVoiceDO> voices = modelVoiceDao.list(Wrappers.getQueryWrapper().eq(ModelVoiceDO::getModelId, id));
        JpowerAssert.isTrue(voices.isEmpty(), JpowerError.Business,
                "该模型下还有 " + voices.size() + " 个音色，请先删除音色");

        return removeById(id);
    }

    @Override
    public List<SelectCodeVo> dropdown() {
        return callModelDao.dropdown(Map.of());
    }

    @Override
    public Pg<ModelVoiceDO> pageVoices(ModelVoiceQueryVO query) {
        return modelVoiceDao.page(query);
    }

    @Override
    public ModelVoiceDO voiceDetail(Long id) {
        JpowerAssert.notNull(id, JpowerError.Business, "音色ID不能为空");
        ModelVoiceDO voice = modelVoiceDao.getById(id);
        JpowerAssert.notNull(voice, JpowerError.Business, "音色不存在");
        return voice;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean createVoice(ModelVoiceDO voice) {
        voice.setId(null);
        normalizeVoice(voice);
        checkVoiceUnique(voice.getModelId(), voice.getVoiceId(), null);
        return modelVoiceDao.save(voice);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateVoice(ModelVoiceDO voice) {
        JpowerAssert.notNull(voice.getId(), JpowerError.Business, "音色ID不能为空");
        ModelVoiceDO existing = modelVoiceDao.getById(voice.getId());
        JpowerAssert.notNull(existing, JpowerError.Business, "音色不存在");
        normalizeVoice(voice);
        checkVoiceUnique(voice.getModelId(), voice.getVoiceId(), voice.getId());
        return modelVoiceDao.updateById(voice);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteVoice(Long id) {
        ModelVoiceDO existing = modelVoiceDao.getById(id);
        JpowerAssert.notNull(existing, JpowerError.Business, "音色不存在");

        List<AgentDO> agents = callAgentDao.list(Wrappers.getQueryWrapper()
                .eq(AgentDO::getModelId, existing.getModelId())
                .eq(AgentDO::getVoice, existing.getVoiceId()));
        JpowerAssert.isTrue(agents.isEmpty(), JpowerError.Business,
                "还有 " + agents.size() + " 个智能体在使用该音色，请先调整智能体音色");

        return modelVoiceDao.removeById(id);
    }

    private void normalizeVoice(ModelVoiceDO voice) {
        voice.setName(Fc.isBlank(voice.getName()) ? null : voice.getName().trim());
        // call_model_voice.description 是 NOT NULL 且无默认值，留空要写空串，不能写 null
        voice.setDescription(Fc.isBlank(voice.getDescription()) ? "" : voice.getDescription().trim());
        voice.setVoiceId(Fc.isBlank(voice.getVoiceId()) ? null : voice.getVoiceId().trim());
        voice.setVoiceFile(Fc.isBlank(voice.getVoiceFile()) ? null : voice.getVoiceFile().trim());
        JpowerAssert.notNull(voice.getModelId(), JpowerError.Business, "所属模型不能为空");
        JpowerAssert.notNull(getById(voice.getModelId()), JpowerError.Business, "所属模型不存在");
        JpowerAssert.notNull(voice.getCreateType(), JpowerError.Business, "创建类型不能为空");
        JpowerAssert.isTrue(voice.getCreateType() >= 0 && voice.getCreateType() <= 2, JpowerError.Business,
                "创建类型只支持 0 模型内置、1 音色克隆、2 音色设计");
        JpowerAssert.notNull(voice.getVoiceId(), JpowerError.Business, "音色ID（传给模型的值）不能为空");
        // 音色文件只用于试听与克隆留档，火山等厂商只认音色ID，允许留空
    }

    /** 同一模型下 voiceId 是模型侧的唯一标识，重复会导致智能体选音色时混淆 */
    private void checkVoiceUnique(Long modelId, String voiceId, Long excludeId) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper()
                .eq(ModelVoiceDO::getModelId, modelId)
                .eq(ModelVoiceDO::getVoiceId, voiceId);
        if (Fc.notNull(excludeId)) {
            wrapper.ne(ModelVoiceDO::getId, excludeId);
        }
        JpowerAssert.isTrue(modelVoiceDao.list(wrapper).isEmpty(), JpowerError.Business,
                "该模型下已存在相同的音色ID：" + voiceId);
    }

    private void normalize(ModelDO model) {
        model.setName(Fc.isBlank(model.getName()) ? null : model.getName().trim());
        model.setProvider(Fc.isBlank(model.getProvider()) ? null : model.getProvider().trim());
        model.setModel(Fc.isBlank(model.getModel()) ? null : model.getModel().trim());
        model.setApiKey(Fc.isBlank(model.getApiKey()) ? null : model.getApiKey().trim());
        String url = Fc.isBlank(model.getUrl()) ? null : model.getUrl().trim();
        JpowerAssert.notNull(url, JpowerError.Business, "模型地址不能为空");
        JpowerAssert.isTrue(url.matches("^(https?|wss?)://.*"), JpowerError.Business,
                "模型地址必须是 http(s):// 或 ws(s):// 开头");
        model.setUrl(url);
    }

    private void checkUnique(String name, Long excludeId) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper().eq(ModelDO::getName, name);
        if (Fc.notNull(excludeId)) {
            wrapper.ne(ModelDO::getId, excludeId);
        }
        JpowerAssert.isTrue(callModelDao.list(wrapper).isEmpty(), JpowerError.Business,
                "模型名称已存在：" + name);
    }
}
