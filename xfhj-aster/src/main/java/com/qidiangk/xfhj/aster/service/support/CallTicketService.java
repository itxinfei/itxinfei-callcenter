package com.qidiangk.xfhj.aster.service.support;

import cn.hutool.core.date.DateUtil;
import com.qidiangk.xfhj.aster.dbs.dao.ticket.CallTicketDao;
import com.qidiangk.xfhj.aster.dbs.dao.ticket.CallTicketLogDao;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.xfhj.aster.utils.PhoneMasker;
import com.qidiangk.xfhj.aster.dbs.entity.ticket.CallTicketDO;
import com.qidiangk.xfhj.aster.dbs.entity.ticket.CallTicketLogDO;
import com.qidiangk.xfhj.aster.pojo.vo.ticket.TicketDetailVO;
import com.qidiangk.xfhj.aster.pojo.vo.ticket.TicketQueryVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import top.jpower.core.dbs.page.PaginationContext;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.Date;
import java.util.List;

/**
 * 轻量工单：建单、派单、处理、关闭。
 *
 * <p>状态就三个，不做流程引擎：1 待派 → 2 处理中 → 3 已关闭。
 * 每次动状态都写一条流转日志，客户再来问进度不用靠人回忆。</p>
 *
 * <p>SLA 按优先级给固定时长：高 2 小时、中 8 小时、低 24 小时。
 * 这些数字先写死在常量里，等真有运营口径要调再抽成配置——现在抽出来只是多一个空配置项。</p>
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallTicketService {

    public static final int STATUS_PENDING = 1;
    public static final int STATUS_HANDLING = 2;
    public static final int STATUS_CLOSED = 3;

    private static final int PRIORITY_LOW = 1;
    private static final int PRIORITY_MID = 2;
    private static final int PRIORITY_HIGH = 3;

    private final CallTicketDao ticketDao;
    private final CallTicketLogDao logDao;
    private final ScreenPopService screenPopService;

    /**
     * 评价低分自动建单。同一通话只建一次，重复回调不会刷出一串工单。
     *
     * @param callId 通话 UniqueID
     * @param phone  客户号码（全号）
     * @param score  归一化后的分值
     * @return 建成功返回工单，已存在或参数不全返回 null
     */
    public CallTicketDO createFromEval(String callId, String phone, int score) {
        if (Fc.isBlank(callId) || Fc.isBlank(phone)) {
            return null;
        }
        List<CallTicketDO> exist = ticketDao.list(Wrappers.getQueryWrapper()
                .eq(CallTicketDO::getCallId, callId).limit(1));
        if (!exist.isEmpty()) {
            return null;
        }
        CallTicketDO form = new CallTicketDO();
        form.setTitle("满意度低分跟进 " + PhoneMasker.mask(phone));
        form.setContent("客户评分 " + score + " 分（满分 5），请尽快回访确认问题是否解决。");
        form.setPhone(phone);
        form.setCallId(callId);
        form.setSource(1);
        form.setCategory("满意度回访");
        form.setPriority(PRIORITY_HIGH);
        return create(form, null);
    }

    /**
     * 从坐席的在途通话直接建单：号码和 LinkedID 由后端补齐，前端不用传号码。
     *
     * <p>为什么不让前端传号码：屏幕上看到的是脱敏值（{@code 138****1234}），
     * 拿它建单会存进一个假号码，以后按号码查历史就全对不上。</p>
     *
     * @param seatId   坐席ID
     * @param title    标题，留空时用"来电跟进 + 脱敏号码"
     * @param operator 操作人
     */
    public CallTicketDO createFromSeat(Long seatId, String title, Long operator) {
        CallInfoDO call = screenPopService.currentCallBySeat(seatId);
        if (call == null || Fc.isBlank(call.getPhone())) {
            throw new IllegalStateException("该坐席当前没有在途通话，无法关联建单");
        }
        CallTicketDO form = new CallTicketDO();
        form.setTitle(Fc.isBlank(title) ? "来电跟进 " + PhoneMasker.mask(call.getPhone()) : title.trim());
        form.setPhone(call.getPhone());
        form.setCallId(call.getLinkedId());
        form.setSource(1);
        form.setPriority(PRIORITY_MID);
        return create(form, operator);
    }

    /**
     * 建单。直接指定处理人的视为已认领，跳过待派。
     */
    public CallTicketDO create(CallTicketDO form, Long operator) {
        if (form == null || Fc.isBlank(form.getTitle())) {
            throw new IllegalStateException("工单标题不能为空");
        }
        int priority = Fc.isNull(form.getPriority()) ? PRIORITY_MID : form.getPriority();
        CallTicketDO ticket = new CallTicketDO();
        ticket.setTicketNo(generateNo());
        ticket.setTitle(form.getTitle().trim());
        ticket.setContent(form.getContent());
        ticket.setPhone(form.getPhone());
        ticket.setCallId(form.getCallId());
        ticket.setSource(Fc.isNull(form.getSource()) ? 2 : form.getSource());
        ticket.setCategory(form.getCategory());
        ticket.setPriority(priority);
        ticket.setCreator(operator);
        ticket.setAssignee(form.getAssignee());
        ticket.setAssigneeGroup(form.getAssigneeGroup());
        ticket.setStatus(Fc.isNull(form.getAssignee()) ? STATUS_PENDING : STATUS_HANDLING);
        ticket.setDeadline(slaDeadline(priority));
        ticketDao.save(ticket);
        writeLog(ticket, "create", null, ticket.getStatus(), operator,
                Fc.isNull(form.getAssignee()) ? "创建工单，待派" : "创建工单并指定处理人");
        return ticket;
    }

    /**
     * 派单：把待派或处理中的单子交给另一个人
     */
    public boolean assign(Long id, Long assignee, Long operator) {
        if (Fc.isNull(assignee)) {
            throw new IllegalStateException("处理人不能为空");
        }
        CallTicketDO ticket = require(id);
        if (ticket.getStatus() == STATUS_CLOSED) {
            throw new IllegalStateException("工单已关闭，不能再派单");
        }
        int from = ticket.getStatus();
        ticket.setAssignee(assignee);
        ticket.setStatus(STATUS_HANDLING);
        ticketDao.updateById(ticket);
        writeLog(ticket, "assign", from, STATUS_HANDLING, operator, "派单给 " + assignee);
        return true;
    }

    /**
     * 派给组：单子挂在技能组下，组里谁都能用"处理"认领。
     * <p>只用于还没指派到人的单子——已经有人负责的单子要换归属，用 {@link #assign} 改派人，
     * 否则一条单子同时挂着人和组，谁也不清楚该谁做。</p>
     */
    public boolean assignGroup(Long id, Long groupId, Long operator) {
        if (Fc.isNull(groupId)) {
            throw new IllegalStateException("处理组不能为空");
        }
        CallTicketDO ticket = require(id);
        if (ticket.getStatus() == STATUS_CLOSED) {
            throw new IllegalStateException("工单已关闭，不能再派单");
        }
        if (!Fc.isNull(ticket.getAssignee())) {
            throw new IllegalStateException("这张单已经有处理人，改派请选人，不要派给组");
        }
        int from = ticket.getStatus();
        ticket.setAssigneeGroup(groupId);
        ticket.setStatus(STATUS_PENDING);
        ticketDao.updateById(ticket);
        writeLog(ticket, "assign", from, STATUS_PENDING, operator, "派给处理组 #" + groupId + "，待认领");
        return true;
    }

    /**
     * 处理：登记处理进展；待派的单子认领后直接进入处理中
     */
    public boolean handle(Long id, String remark, Long operator) {
        CallTicketDO ticket = require(id);
        if (ticket.getStatus() == STATUS_CLOSED) {
            throw new IllegalStateException("工单已关闭，不能再处理");
        }
        int from = ticket.getStatus();
        boolean changed = from != STATUS_HANDLING;
        if (changed) {
            ticket.setStatus(STATUS_HANDLING);
            if (Fc.isNull(ticket.getAssignee())) {
                ticket.setAssignee(operator);
            }
            ticketDao.updateById(ticket);
        }
        writeLog(ticket, "handle", from, ticket.getStatus(), operator,
                Fc.isBlank(remark) ? "登记处理进展" : remark);
        return true;
    }

    /**
     * 关闭：必须写明处理结果，空说明不给关——关掉的单子以后没人能解释当时怎么处理的
     */
    public boolean close(Long id, String remark, Long operator) {
        if (Fc.isBlank(remark)) {
            throw new IllegalStateException("关闭工单必须填写处理结果");
        }
        CallTicketDO ticket = require(id);
        if (ticket.getStatus() == STATUS_CLOSED) {
            throw new IllegalStateException("工单已经关闭");
        }
        int from = ticket.getStatus();
        ticket.setStatus(STATUS_CLOSED);
        ticket.setCloseTime(new Date());
        ticket.setCloseRemark(remark);
        ticketDao.updateById(ticket);
        writeLog(ticket, "close", from, STATUS_CLOSED, operator, remark);
        return true;
    }

    public Pg<CallTicketDO> page(TicketQueryVO query) {
        var wrapper = Wrappers.getQueryWrapper();
        if (query != null) {
            if (Fc.isNotBlank(query.getKeyword())) {
                String kw = query.getKeyword().trim();
                String like = "%" + kw + "%";
                // 标题、工单号、号码三选一命中即可。用原生条件整组加括号，
                // 避免 OR 溢出去影响后面的状态过滤；Lambda 重载在这里会被 and/QueryCondition 抢重载。
                wrapper.and("(title like ? or ticket_no like ? or phone like ?)", like, like, like);
            }
            wrapper.eq(CallTicketDO::getStatus, query.getStatus(), !Fc.isNull(query.getStatus()));
            wrapper.eq(CallTicketDO::getAssignee, query.getAssignee(), !Fc.isNull(query.getAssignee()));
            wrapper.eq(CallTicketDO::getAssigneeGroup, query.getAssigneeGroup(), !Fc.isNull(query.getAssigneeGroup()));
            if (Boolean.TRUE.equals(query.getOverdue())) {
                wrapper.ne(CallTicketDO::getStatus, STATUS_CLOSED)
                        .lt(CallTicketDO::getDeadline, new Date());
            }
        }
        wrapper.orderBy(CallTicketDO::getCreateTime, false);
        return ticketDao.getMapper().pageAs(PaginationContext.page(), wrapper, CallTicketDO.class);
    }

    public TicketDetailVO detail(Long id) {
        CallTicketDO ticket = require(id);
        TicketDetailVO vo = new TicketDetailVO();
        vo.setTicket(ticket);
        List<CallTicketLogDO> logs = logDao.list(Wrappers.getQueryWrapper()
                .eq(CallTicketLogDO::getTicketId, id)
                .orderBy(CallTicketLogDO::getCreateTime, true));
        vo.setLogs(logs);
        return vo;
    }

    private CallTicketDO require(Long id) {
        CallTicketDO ticket = id == null ? null : ticketDao.getById(id);
        if (ticket == null) {
            throw new IllegalStateException("工单不存在");
        }
        return ticket;
    }

    private void writeLog(CallTicketDO ticket, String action, Integer from, Integer to,
                          Long operator, String remark) {
        CallTicketLogDO logEntity = new CallTicketLogDO();
        logEntity.setTicketId(ticket.getId());
        logEntity.setAction(action);
        logEntity.setFromStatus(from);
        logEntity.setToStatus(to);
        logEntity.setOperator(operator);
        logEntity.setRemark(remark);
        logDao.save(logEntity);
    }

    /**
     * 工单号：TK + 年月日时分秒 + 4 位随机，够人看也算得出建单时间
     */
    private String generateNo() {
        String stamp = DateUtil.format(new Date(), "yyyyMMddHHmmss");
        int random = (int) (Math.random() * 9000) + 1000;
        return "TK" + stamp + random;
    }

    private Date slaDeadline(int priority) {
        return switch (priority) {
            case PRIORITY_HIGH -> DateUtil.offsetHour(new Date(), 2);
            case PRIORITY_LOW -> DateUtil.offsetHour(new Date(), 24);
            default -> DateUtil.offsetHour(new Date(), 8);
        };
    }
}
