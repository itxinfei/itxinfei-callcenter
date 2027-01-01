package com.itxinfei.callcenter.maxkb.client;

import com.github.lianjiatech.retrofit.spring.boot.core.RetrofitClient;
import com.itxinfei.callcenter.maxkb.client.po.knowledge.HitTestBO;
import com.itxinfei.callcenter.maxkb.client.po.knowledge.KbParagraphDO;
import com.itxinfei.callcenter.maxkb.config.annotation.Token;
import com.itxinfei.callcenter.maxkb.pojo.vo.SelectVO;
import com.itxinfei.callcenter.platform.rsp.R;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

import java.util.List;

/**
 * 知识库命中测试(hit_test)客户端：admin/api 路径 + @Token 注入 Bearer login-token。
 * <br/>
 * 返回 R&lt;List&gt;：MaxKB 响应体 {code,message,data,status} 与平台 R 字段一致，直接反序列化即可；
 * 不用 @Return 解包（其 BodyCodeConverterFactory 因 converter 注册顺序从未生效，实测 select/hitTest 均 500）。
 * <br/>
 * readTimeoutMs 按实时性收紧（勿沿用 chat 客户端的 readTimeoutMs=0 无限等待），保证端到端在业务侧超时窗口内返回。
 *
 * @author itxinfei（心飞为你飞）
 */
@RetrofitClient(baseUrl = "${maxkb.baseUrl}", path = "admin/api", readTimeoutMs = 1000)
@Token
public interface KnowledgeApiClient {

    /**
     * 知识库命中测试：只检索不生成，返回命中段落（按 similarity 降序）。
     * <br/>
     * data 为命中段落数组；code≠200 由 service 层判定后抛 CallcenterException(509)。
     *
     * @param workspaceId 工作空间ID（path workspace_id）
     * @param knowledgeId 知识库ID（path knowledge_id）
     * @param body        检索请求体
     * @return 命中段落列表包装
     */
    @POST("workspace/{workspaceId}/knowledge/{knowledgeId}/hit_test")
    R<List<KbParagraphDO>> hitTest(@Path("workspaceId") String workspaceId,
                                    @Path("knowledgeId") String knowledgeId,
                                    @Body HitTestBO body);

    /**
     * 知识库下拉列表：GET workspace/default/knowledge?folder_id=xxx（仅元数据查询，无向量检索，耗时远低于 hitTest）。
     * <br/>
     * data 为 {id,name} 数组 → List&lt;SelectVO&gt;；code≠200 由 service 层判定。
     *
     * @param folderId 文件夹ID（根目录传 default）
     * @return 知识库下拉项包装（id=knowledgeId，name=知识库名）
     */
    @GET("workspace/default/knowledge")
    R<List<SelectVO>> select(@Query("folder_id") String folderId);
}
