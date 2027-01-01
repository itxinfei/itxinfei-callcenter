package com.itxinfei.callcenter.aster.controller;

import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.aster.dbs.dao.eval.ServiceEvalRecordDao;
import com.itxinfei.callcenter.aster.dbs.dao.eval.ServiceEvalSettingDao;
import com.itxinfei.callcenter.aster.dbs.entity.eval.ServiceEvalRecordDO;
import com.itxinfei.callcenter.aster.dbs.entity.eval.ServiceEvalSettingDO;
import com.itxinfei.callcenter.aster.pojo.vo.eval.ServiceEvalRecordVO;
import com.itxinfei.callcenter.aster.pojo.vo.eval.ServiceEvalSettingVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.aster.pojo.vo.eval.ServiceEvalQueryVO;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务评价：设置读写与本月概览。
 *
 * <p>后台改的是"怎么评"，不是"评什么"：模式、提示音、超时、重播次数、要不要留言。
 * 改完立即对下一通电话生效，不需要重启。</p>
 *
 * <p>统计口径固定下来，避免口径漂移：</p>
 * <ul>
 *     <li>参评率 = 已评价 / 有效记录（未评价也算分母，那才是客户的选择）；</li>
 *     <li>均分只算已评价记录，未评价不进平均；</li>
 *     <li>满意率 = 分值 4-5 的记录数 / 已评价记录数。</li>
 * </ul>
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "服务评价")
@RestController
@RequestMapping("/service-eval")
@RequiredArgsConstructor
public class ServiceEvalController {

    private final ServiceEvalSettingDao settingDao;
    private final ServiceEvalRecordDao recordDao;

    @Operation(summary = "读取当前租户的评价设置")
    @GetMapping("/setting")
    public R<ServiceEvalSettingVO> setting() {
        return R.data(toSettingVO(settingDao.getEnabled(currentTenant())));
    }

    @Operation(summary = "保存评价设置")
    @PutMapping("/setting")
    public R<Boolean> save(@Validated @RequestBody ServiceEvalSettingDO setting) {
        String tenantCode = currentTenant();
        ServiceEvalSettingDO exists = settingDao.getEnabled(tenantCode);
        ServiceEvalSettingDO target = Fc.isNull(exists) ? new ServiceEvalSettingDO() : exists;
        target.setMode(Fc.isNull(setting.getMode()) ? 1 : setting.getMode());
        target.setPromptFile(setting.getPromptFile());
        target.setKeyTimeoutSeconds(Fc.isNull(setting.getKeyTimeoutSeconds()) ? 5 : setting.getKeyTimeoutSeconds());
        target.setRepeatTimes(Fc.isNull(setting.getRepeatTimes()) ? 1 : setting.getRepeatTimes());
        target.setAllowComment(Fc.isNull(setting.getAllowComment()) ? Boolean.FALSE : setting.getAllowComment());
        // 低分自动建单此前漏了这个字段，前端开关存进来被丢弃，功能形同虚设
        target.setAutoTicketOnLow(Fc.isNull(setting.getAutoTicketOnLow()) ? 0 : setting.getAutoTicketOnLow());
        target.setEnabled(Fc.isNull(setting.getEnabled()) ? Boolean.TRUE : setting.getEnabled());
        target.setTenantCode(tenantCode);
        boolean saved = Fc.isNull(exists) ? settingDao.save(target) : settingDao.updateById(target);
        return R.status(saved);
    }

    @Operation(summary = "本月评价概览")
    @GetMapping("/summary")
    public R<Map<String, Object>> summary() {
        LocalDateTime from = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        // 走聚合查询而不是整月 list：记录量增长后概览接口的内存占用与记录数成正比
        // 手写聚合 SQL 不经 MP 拦截器，租户码必须显式传入（D-T4-01）
        String tenantCode = Fc.toStr(ShieldUtil.getTenantCode(), TenantConstant.DEFAULT_TENANT_CODE);
        Map<String, Object> stat = recordDao.getMapper().summaryOfMonth(from, tenantCode);
        long total = toLong(stat.get("total"));
        long evaluated = toLong(stat.get("evaluated"));
        long satisfied = toLong(stat.get("satisfied"));
        double avg = toDouble(stat.get("avgScore"));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("evaluated", evaluated);
        result.put("joinRate", total == 0 ? 0D : round(evaluated * 100D / total));
        result.put("satisfyRate", evaluated == 0 ? 0D : round(satisfied * 100D / evaluated));
        result.put("avgScore", round(avg));
        return R.data(result);
    }

    /** SUM/COUNT 在 MySQL 返回 BigDecimal，AVG 为 BigDecimal/Double，统一按 Number 取 */
    private static long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private static double toDouble(Object value) {
        return value instanceof Number number ? number.doubleValue() : 0D;
    }

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Operation(summary = "评价明细分页",
            description = "客户按键评分逐条可查：按客户号码/坐席分机/分值段/是否已评价/时间范围筛选；时间支持 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss")
    @GetMapping("/record/page")
    public R<Pg<ServiceEvalRecordVO>> recordPage(ServiceEvalQueryVO query) {
        LocalDateTime begin = parseTime(query.getBeginTime(), false);
        LocalDateTime end = parseTime(query.getEndTime(), true);
        CallcenterAssert.isTrue(begin == null || end == null || !begin.isAfter(end), CallcenterError.Business,
                "结束时间必须晚于开始时间");
        Pg<ServiceEvalRecordDO> source = recordDao.page(query, begin, end);
        return R.data(Pg.of(source.getTotal(), source.getList().stream().map(this::toRecordVO).toList()));
    }

    private ServiceEvalSettingVO toSettingVO(ServiceEvalSettingDO setting) {
        if (setting == null) {
            return null;
        }
        ServiceEvalSettingVO vo = new ServiceEvalSettingVO();
        BeanUtils.copyProperties(setting, vo);
        return vo;
    }

    private ServiceEvalRecordVO toRecordVO(ServiceEvalRecordDO record) {
        ServiceEvalRecordVO vo = new ServiceEvalRecordVO();
        BeanUtils.copyProperties(record, vo);
        return vo;
    }

    /** 支持 yyyy-MM-dd 与 yyyy-MM-dd HH:mm:ss；只传日期时开始取当天 0 点、结束取当天 23:59:59 */
    private LocalDateTime parseTime(String value, boolean endOfDay) {
        if (Fc.isBlank(value)) {
            return null;
        }
        String text = value.trim().replace('T', ' ');
        try {
            if (text.length() == 10) {
                LocalDate day = LocalDate.parse(text);
                return endOfDay ? day.atTime(23, 59, 59) : day.atStartOfDay();
            }
            if (text.length() == 16) {
                return LocalDateTime.parse(text, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            }
            return LocalDateTime.parse(text, DATE_TIME);
        } catch (DateTimeParseException e) {
            CallcenterAssert.isTrue(false, CallcenterError.Business, "时间格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
            return null;
        }
    }

    private double round(double value) {
        return Math.round(value * 10D) / 10D;
    }

    private String currentTenant() {
        try {
            Object[] ids = TenantManager.getTenantIds();
            if (ids != null && ids.length > 0 && ids[0] != null && Fc.isNotBlank(ids[0].toString())) {
                return ids[0].toString();
            }
        } catch (Exception ignored) {
            // 取不到租户上下文时按默认租户，保证页面至少能读到配置
        }
        return "000000";
    }
}
