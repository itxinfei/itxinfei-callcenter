package com.itxinfei.callcenter.aster.dbs.entity.asterisk;

import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import lombok.*;
import com.itxinfei.callcenter.platform.dbs.entity.BaseEntity;

import java.math.BigInteger;

import static com.itxinfei.callcenter.aster.constants.ConstantUtil.ASTERISK_DATASOURCE;

/**
 *  DO
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@Table(value = "ps_contacts", dataSource = ASTERISK_DATASOURCE)
@ToString(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
public class ContactsDO extends BaseEntity {

    /**
     *
     */
    @Id(keyType = KeyType.None)
    private String id;
    /**
     *
     */
    private String uri;
    /**
     *
     */
    private Long expirationTime;
    /**
     *
     */
    private Integer qualifyFrequency;
    /**
     *
     */
    private String outboundProxy;
    /**
     *
     */
    private String path;
    /**
     *
     */
    private String userAgent;
    /**
     *
     */
    private Double qualifyTimeout;
    /**
     *
     */
    private String regServer;
    /**
     *
     */
    private String authenticateQualify;
    /**
     *
     */
    private String viaAddr;
    /**
     *
     */
    private Integer viaPort;
    /**
     *
     */
    private String callId;
    /**
     *
     */
    private String endpoint;
    /**
     *
     */
    private String pruneOnBoot;
    /**
     * 实际列名是 qualify_2xx_only，数字 2xx 不能按驼峰直接转成 qualify2xx_only。
     */
    @Column("qualify_2xx_only")
    private String qualify2xxOnly;

    @Column(ignore = true, isLogicDelete = false)
    @JsonIgnore
    @JSONField(serialize = false)
    private BigInteger deleteTime;

}