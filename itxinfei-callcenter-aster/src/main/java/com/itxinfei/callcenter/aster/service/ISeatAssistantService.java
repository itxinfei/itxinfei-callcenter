package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.pojo.vo.seat.SuggestionVO;
import com.itxinfei.callcenter.aster.realtime.seat.SeatAssistantEvent;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * 坐席实时助手：资格校验 + SSE 事件流。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ISeatAssistantService {

    /**
     * 校验当前登录用户能否订阅该通话的实时助手事件。
     * <p>口径：通话转人工后的在途坐席分机必须是当前用户绑定的分机，防止越权旁听他人通话。
     *
     * @param linkedId 通话 UniqueID（call_info.linked_id）
     */
    void checkAccess(String linkedId);

    /**
     * 按客户这句话召回推荐话术：复用智能体检索链，失败时返回空列表（fail-open，不打断通话）。
     *
     * @param linkedId 通话 UniqueID
     * @param text     客户本句话
     * @return 最多 3 条推荐，无命中或异常时为空列表
     */
    List<SuggestionVO> suggest(String linkedId, String text);

    /** 建立 SSE 连接（调用前必须先通过 {@link #checkAccess}） */
    void openStream(String linkedId, HttpServletRequest request, HttpServletResponse response) throws IOException;

    /** 供会话侧发布事件 */
    void publish(SeatAssistantEvent event);
}
