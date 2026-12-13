package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.dao.tts.mapper.TtsPregenItemMapper;
import com.itxinfei.callcenter.aster.dbs.dao.tts.mapper.TtsPregenTaskMapper;
import com.itxinfei.callcenter.aster.dbs.entity.tts.TtsPregenItemDO;
import com.itxinfei.callcenter.aster.dbs.entity.tts.TtsPregenTaskDO;
import com.itxinfei.callcenter.aster.pojo.vo.tts.TtsPregenVO;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * TTS 批量预生成批次服务：租户写入与批次/明细落库口径。
 *
 * <p>批次和明细都必须带当前租户，否则查询侧被 mybatis-flex 租户条件过滤掉，
 * 页面会报「批次不存在」（D-T5-02）。</p>
 */
class TtsPregenTaskServiceTest {

    private final TtsPregenTaskMapper taskMapper = mock(TtsPregenTaskMapper.class);
    private final TtsPregenItemMapper itemMapper = mock(TtsPregenItemMapper.class);
    private final TtsPregenService ttsPregenService = mock(TtsPregenService.class);
    private final ThreadPoolTaskExecutor ttsPregenExecutor = mock(ThreadPoolTaskExecutor.class);

    private TtsPregenTaskService service;

    @BeforeEach
    void setUp() {
        service = new TtsPregenTaskService(taskMapper, itemMapper, ttsPregenService, ttsPregenExecutor);
        TenantContextHolder.setTenantCode("000000");
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    void submitWritesTenantOnTaskAndEveryItem() {
        service.submit(List.of(vo("第一条"), vo("第二条")), 7L);

        ArgumentCaptor<TtsPregenTaskDO> taskCaptor = ArgumentCaptor.forClass(TtsPregenTaskDO.class);
        verify(taskMapper).insert(taskCaptor.capture());
        assertThat(taskCaptor.getValue().getTenantCode()).isEqualTo("000000");

        ArgumentCaptor<TtsPregenItemDO> itemCaptor = ArgumentCaptor.forClass(TtsPregenItemDO.class);
        verify(itemMapper, times(2)).insert(itemCaptor.capture());
        List<TtsPregenItemDO> items = itemCaptor.getAllValues();
        assertThat(items).extracting(TtsPregenItemDO::getSeq).containsExactly(1, 2);
        assertThat(items).allMatch(item -> "000000".equals(item.getTenantCode()));
    }

    /** 无租户上下文时不允许落库：宁可报错，也不能再写出 tenant_code 为 NULL 的批次 */
    @Test
    void submitWithoutTenantContextIsRejected() {
        TenantContextHolder.clear();

        assertThatThrownBy(() -> service.submit(List.of(vo("第一条")), 7L))
                .isInstanceOf(CallcenterException.class);
        verify(taskMapper, never()).insert(org.mockito.ArgumentMatchers.any());
    }

    private static TtsPregenVO vo(String text) {
        TtsPregenVO vo = new TtsPregenVO();
        vo.setText(text);
        return vo;
    }
}
