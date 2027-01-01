package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.constants.SeatStatusEnum;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.ExtensionCredentialVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SeatWorkbenchVO;
import com.itxinfei.callcenter.aster.pojo.vo.seat.SipClientProfileVO;
import com.itxinfei.callcenter.aster.service.ICallSeatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.controller.BaseController;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import lombok.extern.slf4j.Slf4j;

import java.util.Objects;

/**
 * 人工坐席管理
 *
 * @author itxinfei（心飞为你飞）
 */
@Tag(name = "坐席管理")
@Slf4j
@Validated
@RestController
@RequestMapping("/seat")
@RequiredArgsConstructor
public class SeatController extends BaseController {

    private final ICallSeatService callSeatService;

    @Operation(summary = "坐席分页")
    @GetMapping("/page")
    public R<Pg<SeatVO>> page(SeatQueryVO query) {
        return R.data(callSeatService.page(query));
    }

    @Operation(summary = "坐席详情")
    @GetMapping("/{id}")
    public R<SeatVO> detail(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        return R.data(callSeatService.detail(id));
    }

    @Operation(summary = "新增坐席")
    @PostMapping
    public R<Boolean> save(@Valid @RequestBody CallSeatDO seat) {
        return R.status(callSeatService.create(seat));
    }

    @Operation(summary = "编辑坐席")
    @PutMapping
    public R<Boolean> update(@Valid @RequestBody CallSeatDO seat) {
        return R.status(callSeatService.updateSeat(seat));
    }

    @Operation(summary = "绑定系统用户", description = "换绑/绑定走独立接口，不经过编辑表单，避免误改分机等其他字段")
    @PostMapping("/{id}/bind-user")
    public R<Boolean> bindUser(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id,
                               @Parameter(description = "系统用户ID") @RequestParam("userId") @NotNull Long userId) {
        return R.status(callSeatService.bindUser(id, userId));
    }

    @Operation(summary = "解除坐席与系统用户的绑定", description = "实体更新会忽略 null，解绑只能走这个接口")
    @PostMapping("/{id}/unbind-user")
    public R<Boolean> unbindUser(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callSeatService.unbindUser(id));
    }

    @Operation(summary = "删除坐席", description = "同时回收该坐席分机在 Asterisk 的端点与认证")
    @DeleteMapping("/{id}")
    public R<Boolean> remove(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callSeatService.delete(id));
    }

    @Operation(summary = "切换坐席状态")
    @PostMapping("/{id}/status")
    public R<Boolean> changeStatus(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id,
                                   @Parameter(description = "状态 0:离线 1:空闲 2:通话中 3:小休 4:话后处理")
                                   @RequestParam("status") @NotNull Integer status) {
        return R.status(callSeatService.changeStatus(id, SeatStatusEnum.valueOf(status)));
    }

    @Operation(summary = "强制复位坐席",
            description = "仅用于坐席卡在「通话中」且实际已无通话的场景；快照确认仍有真实通道时拒绝。目标只能到离线 / 空闲 / 话后处理")
    @PostMapping("/{id}/force-reset")
    public R<Boolean> forceReset(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id,
                                 @Parameter(description = "目标状态 0:离线 1:空闲 4:话后处理")
                                 @RequestParam("status") @NotNull Integer status) {
        return R.status(callSeatService.forceReset(id, SeatStatusEnum.valueOf(status)));
    }

    @Operation(summary = "坐席工作台看板", description = "坐席在岗状态、今日话务量、技能组队列人数，前端轮询")
    @GetMapping("/workbench/board")
    public R<SeatWorkbenchVO> board() {
        return R.data(callSeatService.board());
    }

    @Operation(summary = "坐席签入", description = "离线且已绑定分机才能签入，签入后置为空闲；可带 lineId 指定呼出线路")
    @PostMapping("/workbench/{id}/check-in")
    public R<Boolean> checkIn(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id,
                              @Parameter(description = "选用的外呼线路ID，为空走兜底线路")
                              @RequestParam(value = "lineId", required = false) String lineId) {
        return R.status(callSeatService.checkIn(id, lineId));
    }

    @Operation(summary = "坐席签出", description = "通话中不允许签出，签出后置为离线")
    @PostMapping("/workbench/{id}/check-out")
    public R<Boolean> checkOut(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callSeatService.checkOut(id));
    }

    @Operation(summary = "恢复空闲", description = "小休或话后处理结束后回到空闲")
    @PostMapping("/workbench/{id}/resume")
    public R<Boolean> resume(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        return R.status(callSeatService.resume(id));
    }

    @Operation(summary = "绑定分机", description = "写入 ps_aors / ps_auths / ps_endpoints 后返回注册凭据")
    @PostMapping("/{id}/bind-extension")
    public R<ExtensionCredentialVO> bindExtension(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id,
                                                  @Parameter(description = "分机号，2-16 位数字")
                                                  @RequestParam("extension") @NotBlank String extension) {
        return R.data(callSeatService.bindExtension(id, extension));
    }

    @Operation(summary = "查询分机注册凭据", description = "仅限坐席本人或平台根；平台根代取时密码字段脱敏并记审计")
    @GetMapping("/{id}/extension")
    public R<ExtensionCredentialVO> extensionCredential(
            @Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        CallSeatDO seat = callSeatService.getById(id);
        boolean self = isSelf(seat);
        assertCredentialAccess(seat, self, "查询分机注册凭据");
        ExtensionCredentialVO credential = callSeatService.getExtensionCredential(id);
        if (!self) {
            maskCredential(credential);
        }
        return R.data(credential);
    }

    @PostMapping("/{id}/client-profile")
    public R<SipClientProfileVO> clientProfile(
            @Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        CallSeatDO seat = callSeatService.getById(id);
        boolean self = isSelf(seat);
        assertCredentialAccess(seat, self, "查询 SIP 客户端配置");
        SipClientProfileVO profile = callSeatService.getSipClientProfile(id);
        if (!self) {
            profile.setPassword(MASK);
            profile.setWebPassword(MASK);
        }
        return R.data(profile);
    }

    @Operation(summary = "重置分机密码", description = "重建 ps_auths 记录并返回新密码，旧密码立即失效；仅限坐席本人或平台根，全程记审计")
    @PostMapping("/{id}/reset-password")
    public R<ExtensionCredentialVO> resetPassword(@Parameter(description = "坐席ID") @PathVariable("id") @NotNull Long id) {
        CallSeatDO seat = callSeatService.getById(id);
        boolean self = isSelf(seat);
        assertCredentialAccess(seat, self, "重置分机密码");
        ExtensionCredentialVO credential = callSeatService.resetExtensionPassword(id);
        log.warn("坐席凭据审计 action=RESET_PASSWORD operatorId={} operatorLogin={} targetSeatId={} targetUserId={} tenant={} self={}",
                ShieldUtil.getUserId(), ShieldUtil.getLoginId(), id, seat.getUserId(), seat.getTenantCode(), self);
        return R.data(credential);
    }

    /** 凭据类端点的口令掩码：非本人查看时下发，避免明文落前端/浏览器历史。 */
    private static final String MASK = "******";

    /** 目标坐席是否就是当前登录用户本人。 */
    private boolean isSelf(CallSeatDO seat) {
        Long currentUserId = ShieldUtil.getUserId();
        return currentUserId != null && Objects.equals(seat.getUserId(), currentUserId);
    }

    /**
     * 凭据访问鉴权：仅坐席本人或平台根可读/重置；其余登录用户一律 403（SEC-12）。
     * 平台根代取记审计日志（仓库暂无通用操作日志表，先走结构化日志）。
     */
    private void assertCredentialAccess(CallSeatDO seat, boolean self, String action) {
        CallcenterAssert.notNull(seat, CallcenterError.Business, "坐席不存在");
        if (self) {
            return;
        }
        if (ShieldUtil.isRoot()) {
            log.warn("坐席凭据审计 action={} operatorId={} operatorLogin={} targetSeatId={} targetUserId={} tenant={} self=false",
                    action, ShieldUtil.getUserId(), ShieldUtil.getLoginId(), seat.getId(), seat.getUserId(), seat.getTenantCode());
            return;
        }
        log.warn("坐席凭据访问拒绝 action={} operatorId={} operatorLogin={} targetSeatId={} targetUserId={} tenant={}",
                action, ShieldUtil.getUserId(), ShieldUtil.getLoginId(), seat.getId(), seat.getUserId(), seat.getTenantCode());
        CallcenterAssert.isTrue(false, CallcenterError.Auth, "无权访问他人坐席凭据");
    }

    private void maskCredential(ExtensionCredentialVO credential) {
        credential.setPassword(MASK);
    }
}
