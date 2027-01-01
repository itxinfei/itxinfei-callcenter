package com.itxinfei.callcenter.aster.dbs.entity.asterisk;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Table;
import lombok.Data;

import java.util.Date;

import static com.itxinfei.callcenter.aster.constants.ConstantUtil.ASTERISK_DATASOURCE;

/**
 * Asterisk CDR 原始话单（只读）。
 * <p>
 * cdr 由 Asterisk 的 cdr_odbc 后端直接写入 MySQL（itxinfei_callcenter_asterisk 库），没有主键、没有租户列，
 * 本工程只做滚动窗口回捞查询，不做任何写操作。列名是 Asterisk 风格全小写无分隔，
 * 与 Java 驼峰不一致的字段用 {@link Column} 显式指定列名。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Table(value = "cdr", dataSource = ASTERISK_DATASOURCE)
@Data
public class AsteriskCdrDO {

    @Column("accountcode")
    private String accountCode;

    /** 主叫侧：坐席分机或外线号码 */
    private String src;

    /** 被叫侧 */
    private String dst;

    /** dialplan context，回捞只扫 from-internal / outbound-dialer */
    private String dcontext;

    private String clid;

    /** 主叫通道，形如 PJSIP/t000001_3002-00000185 或 Local/3002@from-internal-xxx;2 */
    private String channel;

    @Column("dstchannel")
    private String dstChannel;

    @Column("lastapp")
    private String lastApp;

    @Column("lastdata")
    private String lastData;

    /** 呼叫发起时间 */
    private Date start;

    /** 接通时间，未接通为 NULL */
    private Date answer;

    /** 挂断时间 */
    private Date end;

    @Column("calldate")
    private Date callDate;

    /** 总时长（秒） */
    private Integer duration;

    @Column("billsec")
    private Integer billSec;

    /** ANSWERED / NO ANSWER / BUSY / CANCEL / CONGESTION ... */
    private String disposition;

    @Column("amaflags")
    private String amaFlags;

    /** 网页拨号会写 itxinfei-callcenter-ct-<uuid> */
    @Column("userfield")
    private String userField;

    /** 本条腿的 uniqueid */
    @Column("uniqueid")
    private String uniqueId;

    /** 同一通电话所有腿共用的 linkedid，等于主腿的 uniqueid */
    @Column("linkedid")
    private String linkedId;

    @Column("peeraccount")
    private String peerAccount;

    private Integer sequence;
}
