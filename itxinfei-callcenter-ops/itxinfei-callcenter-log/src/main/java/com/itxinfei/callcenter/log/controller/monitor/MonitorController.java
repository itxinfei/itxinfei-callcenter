package com.itxinfei.callcenter.log.controller.monitor;

import com.github.xiaoymin.knife4j.annotations.Ignore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.itxinfei.callcenter.platform.auth.annotation.Function;
import com.itxinfei.callcenter.platform.auth.annotation.Menu;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.dbs.support.WrapperKeyword;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.constants.ImportExportConstants;
import com.itxinfei.callcenter.platform.export.property.ExportProperties;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.annotation.OperateLog;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.support.excel.BeanExcelUtil;
import com.itxinfei.callcenter.platform.util.support.excel.ExportFileCleaner;
import com.itxinfei.callcenter.platform.util.DateUtil;
import com.itxinfei.callcenter.platform.util.FileUtil;
import com.itxinfei.callcenter.log.dbs.entity.LogMonitorResult;
import com.itxinfei.callcenter.log.pojo.vo.MonitorResultVO;
import com.itxinfei.callcenter.log.service.MonitorResultService;

import java.io.File;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.platform.exception.annotation.OperateLog.BusinessType.EXPORT;

/**
 * @author itxinfei（心飞为你飞）
 * @Date 2021/4/15 0015 21:06
 */
@Slf4j
@Tag(name = "接口监控")
@RestController
@RequestMapping("/monitor/log")
@AllArgsConstructor
public class MonitorController extends BaseController {

    private final MonitorResultService monitorResultService;
    /** 导出落盘配置（D-T13-06：目录可配 + 过期清理，不再写死 jar 同级目录） */
    private final ExportProperties exportProperties;

    @Function(value = "监控结果",menus = {
            @Menu(client = "admin",menuCode = "MONITOR_RESULT",code = "MONITOR_RESULTS_LIST",type = Menu.TYPE.INTERFACE)
    })
    @Operation(summary = "监控结果列表", description = "默认查询最近一个月得")
    @Parameters({
		@Parameter(name = "pageNum", description = "第几页", example = "1", schema = @Schema(defaultValue = "1", type = "integer"), in = ParameterIn.QUERY, required = true),
		@Parameter(name = "pageSize", description = "每页长度", example = "10", schema = @Schema(defaultValue = "10", type = "integer"), in = ParameterIn.QUERY, required = true),
        @Parameter(name = "name_eq", description = "服务名称", in = ParameterIn.QUERY),
        @Parameter(name = "path", description = "接口地址", in = ParameterIn.QUERY),
        @Parameter(name = "createTime_dategt", description = "开始时间", in = ParameterIn.QUERY),
        @Parameter(name = "createTime_datelt", description = "结束时间", in = ParameterIn.QUERY)
    })
    @GetMapping(value = "/list",produces="application/json")
    public R<Pg<MonitorResultVO>> list(@Ignore @RequestParam(required = false) Map<String,Object> map){
        return R.data(monitorResultService.pageList(initMap(map)));
    }

    private Map<String,Object> initMap(Map<String,Object> map){
        if (!map.containsKey("createTime" + WrapperKeyword.DATE_GT.getSuffixKeyword())){
            map.put("createTime" + WrapperKeyword.DATE_GT.getSuffixKeyword(), DateUtil.formatDateTime(DateUtil.offsetDay(new Date(), -30)));
        }

        if (!map.containsKey("createTime" + WrapperKeyword.DATE_LT.getSuffixKeyword())){
            map.put("createTime" + WrapperKeyword.DATE_LT.getSuffixKeyword(),DateUtil.now());
        }
        return map;
    }

    @Function(value = "导出监控结果",menus = {
		@Menu(client = "admin",menuCode = "MONITOR_RESULT",code = "MONITOR_RESULTS_EXPORT",type = Menu.TYPE.BTN)
    })
    @Operation(summary = "导出结果列表")
    @OperateLog(title = "导出监控结果", businessType = EXPORT)
    @Parameters({
		@Parameter(name = "pageNum", description = "第几页", example = "1", schema = @Schema(defaultValue = "1", type = "integer"), in = ParameterIn.QUERY, required = true),
		@Parameter(name = "pageSize", description = "每页长度", example = "10", schema = @Schema(defaultValue = "10", type = "integer"), in = ParameterIn.QUERY, required = true),
        @Parameter(name = "name", description = "服务名称", in = ParameterIn.QUERY),
        @Parameter(name = "path", description = "接口地址", in = ParameterIn.QUERY),
        @Parameter(name = "createTime_dategt", description = "开始时间", in = ParameterIn.QUERY),
        @Parameter(name = "createTime_datelt", description = "结束时间", in = ParameterIn.QUERY)
    })
    @GetMapping(value = "/export")
    public void export(@Ignore @RequestParam(required = false) Map<String,Object> map) throws IOException {
        // 按上限+1 探针：命中超过统一上限即拒绝，避免全量导出拖库（口径同 CDR/用户导出）
        List<LogMonitorResult> list = monitorResultService.list(Wrappers.getQueryWrapper(initMap(map))
                .orderBy(LogMonitorResult::getCreateTime).desc()
                .limit(ImportExportConstants.MAX_EXPORT_ROWS + 1));
        CallcenterAssert.isTrue(list.size() <= ImportExportConstants.MAX_EXPORT_ROWS, CallcenterError.Business,
                ImportExportConstants.exceedMessage());

        BeanExcelUtil<LogMonitorResult> beanExcelUtil = new BeanExcelUtil<>(LogMonitorResult.class, exportProperties.normalizedDirectory());
		String str = beanExcelUtil.exportExcel(list, "监控结果");
        File file = new File(exportProperties.normalizedDirectory() + File.separator + str);
        FileUtil.download(file, getResponse(), "接口监控.xlsx");
        cleanExportDir();
    }

	/**
	 * 导出后按保留期清理落盘目录里的过期 .xlsx（D-T13-06）
	 */
	private void cleanExportDir() {
		int deleted = ExportFileCleaner.cleanExpired(
				new File(exportProperties.normalizedDirectory()), exportProperties.getRetentionHours());
		if (deleted > 0) {
			log.info("导出目录清理完成==>>dir={}, deleted={}", exportProperties.normalizedDirectory(), deleted);
		}
	}
}
