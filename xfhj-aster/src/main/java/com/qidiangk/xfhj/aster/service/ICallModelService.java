package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.model.ModelDO;
import com.qidiangk.xfhj.aster.dbs.entity.model.ModelVoiceDO;
import com.qidiangk.xfhj.aster.pojo.vo.SelectCodeVo;
import com.qidiangk.xfhj.aster.pojo.vo.model.CallModelListVO;
import com.qidiangk.xfhj.aster.pojo.vo.model.ModelQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.model.ModelProbeVO;
import com.qidiangk.xfhj.aster.pojo.vo.model.ModelVerifyVO;
import com.qidiangk.xfhj.aster.pojo.vo.model.ModelVoiceQueryVO;
import com.qidiangk.xfhj.platform.dbs.service.BaseService;
import com.qidiangk.xfhj.platform.rsp.Pg;

import java.util.List;

/**
 * 模型配置 Service
 *
 * @author 心飞
 */
public interface ICallModelService extends BaseService<ModelDO> {

    /** 模型分页列表，不返回 API Key */
    Pg<CallModelListVO> page(ModelQueryVO query);

    /** 模型详情，含 API Key，供编辑回填 */
    ModelDO detail(Long id);

    /** 连通性探测：解析域名并做 TCP 建连，不发送业务报文 */
    ModelProbeVO probe(Long id);

    /**
     * 接入检测：DNS → TCP → Key 鉴权 → 模型名，四段独立给结论
     * <br/>
     * 与 {@link #probe(Long)} 的区别是<b>真的拿 Key 发一次请求</b>，能区分"网络不通 / Key 无效 / 模型名不被认可"。
     *
     * @param id 模型ID
     * @return 分层检测报告
     */
    ModelVerifyVO verify(Long id);

    boolean create(ModelDO model);

    boolean update(ModelDO model);

    /** 删除前校验是否仍被智能体或音色引用 */
    boolean delete(Long id);

    /** 下拉选项：智能体装配模型时使用 */
    List<SelectCodeVo> dropdown();

    /** 音色分页列表 */
    Pg<ModelVoiceDO> pageVoices(ModelVoiceQueryVO query);

    ModelVoiceDO voiceDetail(Long id);

    boolean createVoice(ModelVoiceDO voice);

    boolean updateVoice(ModelVoiceDO voice);

    /** 删除前校验是否仍被智能体选用 */
    boolean deleteVoice(Long id);
}
