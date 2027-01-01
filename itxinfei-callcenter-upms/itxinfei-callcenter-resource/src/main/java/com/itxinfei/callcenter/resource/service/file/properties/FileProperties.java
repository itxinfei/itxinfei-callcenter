package com.itxinfei.callcenter.resource.service.file.properties;

import cn.hutool.core.util.StrUtil;
import lombok.Data;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.Serializable;

/**
 * 文件配置类
 * <p>
 * 包含文件上传的各种配置选项与下载链接加密密钥
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Component
@ConfigurationProperties("itxinfei-callcenter.file")
public class FileProperties implements Serializable, InitializingBean {

    private static final long serialVersionUID = -6380298514488155175L;

    /**
     * 文件下载链接加密密钥：必须经环境变量 {@code ITXINFEI_CALLCENTER_FILE_DES_KEY} 注入，缺失时启动失败。
     * <p>历史链接使用 {@code COREFILEENCRYPTKEY20200720}，升级时先配成该值即可平滑兼容。</p>
     */
    private String desKey;

    /**
     * 密钥缺失直接阻断启动，避免带内置/明文密钥上线后被伪造任意文件下载链接
     */
    @Override
    public void afterPropertiesSet() {
        if (StrUtil.isBlank(desKey)) {
            throw new IllegalStateException("缺少文件下载加密密钥：请配置环境变量 ITXINFEI_CALLCENTER_FILE_DES_KEY"
                    + "（itxinfei-callcenter.file.des-key）；沿用历史值可保持既有下载链接可用");
        }
    }

    /**
     * 服务器配置
     *
     * @author itxinfei（心飞为你飞）
     */
    private Server server = new Server();

    /**
     * FastDFS配置
     *
     * @author itxinfei（心飞为你飞）
     */
    private FastDfs fastDfs = new FastDfs();

    @Data
    public final static class Server implements Serializable {

        private static final long serialVersionUID = 3018113038684389280L;

        /**
         * 外链域名
         *
         * @author itxinfei（心飞为你飞）
         */
        private String domain;
        /**
         * 上传文件保存路径
         *
         * @author itxinfei（心飞为你飞）
         */
        private String path;
    }

    @Data
    public final static class FastDfs implements Serializable{

        private static final long serialVersionUID = 2927648883910932669L;

        /**
         * 外链域名
         *
         * @author itxinfei（心飞为你飞）
         */
        private String domain;

    }
}
