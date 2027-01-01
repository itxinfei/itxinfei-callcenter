package com.itxinfei.callcenter.maxkb.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.itxinfei.callcenter.maxkb.api.feign.dto.KbHitTestDTO;
import com.itxinfei.callcenter.maxkb.api.feign.dto.KbParagraphVO;
import com.itxinfei.callcenter.maxkb.client.KnowledgeApiClient;
import com.itxinfei.callcenter.maxkb.client.po.knowledge.HitTestBO;
import com.itxinfei.callcenter.maxkb.client.po.knowledge.KbParagraphDO;
import com.itxinfei.callcenter.maxkb.pojo.vo.SelectVO;
import com.itxinfei.callcenter.maxkb.service.IKnowledgeService;
import com.itxinfei.callcenter.platform.constants.ReturnConstants;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.rsp.R;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 知识库检索服务实现：调 MaxKB hit_test + 内部术语映射（hybrid→blend）+ DO→VO。
 * <br/>
 * 鉴权/baseUrl/Token/重试全部由既有 @Token + MaxKBTokenInterceptor + MaxKBProperty 内聚，本类不感知。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeServiceImpl implements IKnowledgeService {

    private final KnowledgeApiClient knowledgeApiClient;

    @Override
    public List<KbParagraphVO> hitTest(KbHitTestDTO req) {
        R<List<KbParagraphDO>> rsp = knowledgeApiClient.hitTest(
                req.getWorkspaceId(), req.getKnowledgeId(),
                HitTestBO.builder()
                        .queryText(req.getQueryText())
                        .topNumber(req.getTopNumber())
                        .similarity(req.getSimilarity())
                        .searchMode(req.getSearchMode())
                        .build());
        checkCode(rsp);
        List<KbParagraphDO> data = rsp.getData();
        return (data == null ? List.<KbParagraphDO>of() : data).stream()
                .map(d -> BeanUtil.copyProperties(d, KbParagraphVO.class))
                .toList();
    }

    @Override
    public List<SelectVO> select() {
        R<List<SelectVO>> rsp = knowledgeApiClient.select("default");
        checkCode(rsp);
        List<SelectVO> data = rsp.getData();
        return data == null ? List.of() : data;
    }

    /**
     * MaxKB 返回码判定：非 200 统一抛 CallcenterException(509)，由全局异常处理器原样回传 message。
     */
    private void checkCode(R<?> rsp) {
        if (rsp == null || rsp.getCode() != ReturnConstants.RECODE_SUCCESS) {
            String msg = rsp == null ? "MaxKB无响应" : rsp.getMessage();
            log.warn("MaxKB调用失败 code={} msg={}", rsp == null ? null : rsp.getCode(), msg);
            throw new CallcenterException(509, "MaxKB: " + msg);
        }
    }

}
