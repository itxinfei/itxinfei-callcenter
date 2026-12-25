package com.itxinfei.callcenter.aster.listener;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.service.impl.CallRecordRecorder;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * AMD 结果回传：dialplan 宏抛回的 UserEvent 必须按 linked_id 找到 call_info 并立即落库（D-T56-04）。
 */
@ExtendWith(MockitoExtension.class)
class AmdResultListenerTest {

    @Mock
    private CallInfoDao callInfoDao;

    @Mock
    private CallRecordRecorder callRecordRecorder;

    private AmdResultListener listener;

    @BeforeEach
    void setUp() {
        listener = new AmdResultListener(callInfoDao, callRecordRecorder);
    }

    @Test
    void persistsAmdResultByLinkedIdUnderCallTenant() {
        AmdEvent event = event("1701234567.0001", "MACHINE");
        CallInfoDO call = new CallInfoDO().setLinkedId("1701234567.0001");
        call.setTenantCode("000001");
        when(callInfoDao.getOneByField(any(), eq("1701234567.0001"))).thenReturn(call);

        try (var tenant = mockStatic(TenantBroker.class, invocation -> {
            // 直接执行回调：AMI 线程没有租户上下文，靠这通电话的租户落库
            if ("runAs".equals(invocation.getMethod().getName()) && invocation.getArgument(1) instanceof TenantBroker.RunAs) {
                invocation.<TenantBroker.RunAs<Object>>getArgument(1).run(invocation.getArgument(0));
            }
            return null;
        })) {
            listener.onAmdResult(event);

            tenant.verify(() -> TenantBroker.runAs(eq("000001"), any()));
        }
        verify(callRecordRecorder).applyAmdResult(call, "MACHINE");
    }

    /** 缺 linkedId/status 的事件不能乱写库，但也不能把 AMI 线程带崩 */
    @Test
    void ignoresIncompleteEvent() {
        listener.onAmdResult(event("   ", "HUMAN"));
        listener.onAmdResult(event("1701234567.0001", null));

        verifyNoInteractions(callInfoDao, callRecordRecorder);
    }

    /** linkedId 查不到记录（延迟事件/记录未落）只告警，不抛异常 */
    @Test
    void missingCallOnlyWarns() {
        when(callInfoDao.getOneByField(any(), eq("not-exist"))).thenReturn(null);

        listener.onAmdResult(event("not-exist", "FAX"));

        verifyNoInteractions(callRecordRecorder);
    }

    /** 真实事件对象：属性由 asterisk-java 按 setter 名全小写映射填入 */
    private static AmdEvent event(String linkedId, String status) {
        AmdEvent event = new AmdEvent(new Object());
        event.setLinkedId(linkedId);
        event.setStatus(status);
        return event;
    }
}
