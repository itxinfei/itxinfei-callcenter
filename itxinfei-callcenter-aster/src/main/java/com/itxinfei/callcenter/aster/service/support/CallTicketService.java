package com.itxinfei.callcenter.aster.service.support;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.tenant.TenantManager;
import com.itxinfei.callcenter.aster.dbs.dao.customer.CallCustomerDao;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSeatSkillDao;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.CallTicketDao;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.CallTicketLogDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.customer.CallCustomerDO;
import com.itxinfei.callcenter.aster.dbs.entity.seat.CallSeatDO;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSeatSkillDO;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketDO;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallTicketLogDO;
import com.itxinfei.callcenter.aster.pojo.vo.customer.CustomerVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketLogVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.TicketVO;
import com.itxinfei.callcenter.aster.service.INotifyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.BeanUtils;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 轻量工单：建单、派单、处理、关闭。
 *
 * <p>状态就三个，不做流程引擎：1 待派 → 2 处理中 → 3 已关闭。
 * 每次动状态都写一条流转日志，客户再来问进度不用靠人回忆。</p>
 *
 * <p>SLA 按优先级给固定时长：高 2 小时、中 8 小时、低 24 小时。
 * 这些数字先写死在常量里，等真有运营口径要调再抽成配置——现在抽出来只是多一个空配置项。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallTicketService {

    public static final int STATUS_PENDING = 1;
    public static final int STATUS_HANDLING = 2;
    public static final int STATUS_CLOSED = 3;
    /**
     * 已作废：误建/重复的单子不处理，但保留痕迹可查。
     * <br/>与已关闭同为终态，不能再派单、处理或关闭。
     */
    public static final int STATUS_CANCELLED = 4;

    /** 终态：已关闭或已作废，状态不可再流转 */
    private static boolean isFinished(int status) {
        return status == STATUS_CLOSED || status == STATUS_CANCELLED;
    }

    private static final int PRIORITY_LOW = 1;
    private static final int PRIORITY_MID = 2;
    private static final int PRIORITY_HIGH = 3;

    private final CallTicketDao ticketDao;
    private final CallTicketLogDao logDao;
    private final ScreenPopService screenPopService;
    private final CallSeatDao seatDao;
    private final CallSeatSkillDao seatSkillDao;
    private final INotifyService notifyService;
    private final CallCustomerDao customerDao;
    /** 详情里的客户档案出参复用客户档案服务的脱敏映射，避免同一份字段抄两遍 */
    private final CallCustomerService customerService;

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
        return createInternal(form, null);
    }

    /** 语音留言工单分类，与满意度回访分开，同一通电话两类单子可以并存 */
    public static final String CATEGORY_VOICEMAIL = "语音留言";

    /** 留言转写全文进工单内容的长度上限，超出截断——ASR 全文可能很长，工单是给人看摘要的 */
    private static final int VOICEMAIL_CONTENT_MAX = 800;

    /**
     * 语音留言自动建单：AMD 判机器应答（答录机/信箱）且转写出文本时，把留言内容建成跟进单。
     *
     * <p>幂等按「通话 UniqueID + 分类」：同一通留言重复触发只建一张；
     * 与低分建单（仅按 callId 幂等）不互相吞掉。电话是机器接的，客户留了言在等回电，优先级给高。</p>
     *
     * @param linkedId 通话 UniqueID
     * @param phone    客户号码（全号，可空）
     * @param text     ASR 转写全文（可空，空则不建单）
     * @return 建成功返回工单，已存在或没有留言文本返回 null
     */
    public CallTicketDO createFromVoicemail(String linkedId, String phone, String text) {
        if (Fc.isBlank(linkedId) || Fc.isBlank(text)) {
            return null;
        }
        List<CallTicketDO> exist = ticketDao.list(Wrappers.getQueryWrapper()
                .eq(CallTicketDO::getCallId, linkedId)
                .eq(CallTicketDO::getCategory, CATEGORY_VOICEMAIL)
                .limit(1));
        if (!exist.isEmpty()) {
            return null;
        }
        String content = "客户在答录机/信箱留下语音留言，ASR 转写如下"
                + (text.length() > VOICEMAIL_CONTENT_MAX ? "（已截断）" : "") + "：\n"
                + StrUtil.maxLength(text, VOICEMAIL_CONTENT_MAX)
                + "\n请尽快回拨确认客户需求。";
        CallTicketDO form = new CallTicketDO();
        form.setTitle("语音留言跟进 " + PhoneMasker.mask(phone));
        form.setContent(content);
        form.setPhone(phone);
        form.setCallId(linkedId);
        form.setSource(1);
        form.setCategory(CATEGORY_VOICEMAIL);
        form.setPriority(PRIORITY_HIGH);
        return createInternal(form, null);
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
    public TicketVO createFromSeat(Long seatId, String title, Long operator) {
        CallInfoDO call = screenPopService.currentCallBySeat(seatId);
        // D-T12-02：用户可自助修正的业务校验统一走 CallcenterException（Business=300），不再落 500「系统繁忙」
        CallcenterAssert.isTrue(call != null && Fc.isNotBlank(call.getPhone()),
                CallcenterError.Business, "该坐席当前没有在途通话，无法关联建单");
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
     *
     * <p>DEC-17：对外只出 {@link TicketVO}；内部自动建单（低分回访、语音留言）仍走 {@link #createInternal} 拿实体。</p>
     */
    public TicketVO create(CallTicketDO form, Long operator) {
        return toSavedVO(createInternal(form, operator));
    }

    /** 建单落库，返回带主键的实体；出参转换统一走 {@link #toVO(CallTicketDO)} */
    private CallTicketDO createInternal(CallTicketDO form, Long operator) {
        CallcenterAssert.isTrue(form != null && Fc.isNotBlank(form.getTitle()),
                CallcenterError.Business, "工单标题不能为空");
        int priority = Fc.isNull(form.getPriority()) ? PRIORITY_MID : form.getPriority();
        CallTicketDO ticket = new CallTicketDO();
        ticket.setTicketNo(generateNo());
        ticket.setTitle(form.getTitle().trim());
        ticket.setContent(form.getContent());
        ticket.setPhone(form.getPhone());
        ticket.setCallId(form.getCallId());
        ticket.setCustomerId(resolveCustomerId(form.getCustomerId(), form.getPhone()));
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
        CallcenterAssert.notNull(assignee, CallcenterError.Business, "处理人不能为空");
        CallTicketDO ticket = require(id);
        CallcenterAssert.isTrue(!isFinished(ticket.getStatus()),
                CallcenterError.Business, "工单已关闭或已作废，不能再派单");
        int from = ticket.getStatus();
        ticket.setAssignee(assignee);
        ticket.setStatus(STATUS_HANDLING);
        ticketDao.updateById(ticket);
        writeLog(ticket, "assign", from, STATUS_HANDLING, operator, "派单给 " + assignee);
        notifyService.send(assignee, INotifyService.TYPE_ASSIGN,
                "工单派给你：" + ticket.getTitle(),
                deadlineText("工单 " + ticket.getTicketNo() + " 已指派给你处理", ticket.getDeadline()),
                ticket.getId());
        return true;
    }

    /**
     * 派给组：单子挂在技能组下，组里谁都能用"处理"认领。
     * <p>只用于还没指派到人的单子——已经有人负责的单子要换归属，用 {@link #assign} 改派人，
     * 否则一条单子同时挂着人和组，谁也不清楚该谁做。</p>
     */
    public boolean assignGroup(Long id, Long groupId, Long operator) {
        CallcenterAssert.notNull(groupId, CallcenterError.Business, "处理组不能为空");
        CallTicketDO ticket = require(id);
        CallcenterAssert.isTrue(!isFinished(ticket.getStatus()),
                CallcenterError.Business, "工单已关闭或已作废，不能再派单");
        CallcenterAssert.isTrue(Fc.isNull(ticket.getAssignee()), CallcenterError.Business,
                "这张单已经有处理人，改派请选人，不要派给组");
        int from = ticket.getStatus();
        ticket.setAssigneeGroup(groupId);
        ticket.setStatus(STATUS_PENDING);
        ticketDao.updateById(ticket);
        writeLog(ticket, "assign", from, STATUS_PENDING, operator, "派给处理组 #" + groupId + "，待认领");
        notifyService.sendToUsers(groupUserIds(groupId), INotifyService.TYPE_GROUP_CLAIM,
                "工单待认领：" + ticket.getTitle(),
                "工单 " + ticket.getTicketNo() + " 已派到你们组，谁先接到客户谁先认领。",
                ticket.getId());
        return true;
    }

    /**
     * 处理：登记处理进展；待派的单子认领后直接进入处理中
     */
    public boolean handle(Long id, String remark, Long operator) {
        CallTicketDO ticket = require(id);
        CallcenterAssert.isTrue(!isFinished(ticket.getStatus()),
                CallcenterError.Business, "工单已关闭或已作废，不能再处理");
        int from = ticket.getStatus();
        boolean changed = from != STATUS_HANDLING;
        boolean claimed = false;
        if (changed) {
            // 待派 + 挂在组上 = 认领动作，只有组内成员能认领；
            // 已经处理中的单子谁都能补记录（主管查进度、同事帮记，别卡死）
            assertGroupMember(ticket, operator);
            ticket.setStatus(STATUS_HANDLING);
            claimed = Fc.isNull(ticket.getAssignee());
            if (claimed) {
                ticket.setAssignee(operator);
            }
            ticketDao.updateById(ticket);
        }
        writeLog(ticket, "handle", from, ticket.getStatus(), operator,
                Fc.isBlank(remark) ? "登记处理进展" : remark);
        // 只在认领那一刻告知创建人，之后补记录不刷屏
        if (claimed && Fc.notNull(ticket.getCreator()) && !ticket.getCreator().equals(operator)) {
            notifyService.send(ticket.getCreator(), INotifyService.TYPE_CLAIMED,
                    "你的工单被认领：" + ticket.getTitle(),
                    "工单 " + ticket.getTicketNo() + " 已被认领处理。",
                    ticket.getId());
        }
        return true;
    }

    /**
     * 关闭：必须写明处理结果，空说明不给关——关掉的单子以后没人能解释当时怎么处理的
     */
    public boolean close(Long id, String remark, Long operator) {
        CallcenterAssert.isTrue(Fc.isNotBlank(remark), CallcenterError.Business, "关闭工单必须填写处理结果");
        CallTicketDO ticket = require(id);
        CallcenterAssert.isTrue(ticket.getStatus() != STATUS_CLOSED,
                CallcenterError.Business, "工单已经关闭");
        CallcenterAssert.isTrue(ticket.getStatus() != STATUS_CANCELLED,
                CallcenterError.Business, "工单已作废，不能再关闭");
        int from = ticket.getStatus();
        ticket.setStatus(STATUS_CLOSED);
        ticket.setCloseTime(new Date());
        ticket.setCloseRemark(remark);
        ticketDao.updateById(ticket);
        writeLog(ticket, "close", from, STATUS_CLOSED, operator, remark);
        if (Fc.notNull(ticket.getCreator()) && !ticket.getCreator().equals(operator)) {
            notifyService.send(ticket.getCreator(), INotifyService.TYPE_CLOSED,
                    "工单已关闭：" + ticket.getTitle(),
                    "处理结果：" + remark, ticket.getId());
        }
        return true;
    }

    /**
     * 作废：误建或重复的单子走这里——不处理，但留下痕迹可查，避免测试单越攒越多。
     *
     * <p>只能作废还没关掉的单子；已经关闭的说明真处理过，不能悄悄抹掉。
     * 已作废的重复点作废直接拒绝，不重复写日志。</p>
     */
    public boolean cancel(Long id, String remark, Long operator) {
        CallTicketDO ticket = require(id);
        CallcenterAssert.isTrue(ticket.getStatus() != STATUS_CLOSED,
                CallcenterError.Business, "工单已关闭，不能作废");
        CallcenterAssert.isTrue(ticket.getStatus() != STATUS_CANCELLED,
                CallcenterError.Business, "工单已是作废状态");
        int from = ticket.getStatus();
        ticket.setStatus(STATUS_CANCELLED);
        ticketDao.updateById(ticket);
        writeLog(ticket, "cancel", from, STATUS_CANCELLED, operator,
                Fc.isBlank(remark) ? "作废工单" : remark.trim());
        return true;
    }

    public Pg<TicketVO> page(TicketQueryVO query) {
        var wrapper = Wrappers.getQueryWrapper();
        if (query != null) {
            if (Fc.isNotBlank(query.getKeyword())) {
                String kw = query.getKeyword().trim();
                String like = "%" + kw + "%";
                // 标题、工单号、号码三选一命中即可。用原生条件整组加括号，
                // 避免 OR 溢出去影响后面的状态过滤；Lambda 重载在这里会被 and/QueryCondition 抢重载。
                wrapper.and("(title like ? or ticket_no like ? or phone like ?)", like, like, like);
            }
            applyScope(wrapper, query);
            wrapper.eq(CallTicketDO::getStatus, query.getStatus(), !Fc.isNull(query.getStatus()));
            wrapper.eq(CallTicketDO::getAssignee, query.getAssignee(), !Fc.isNull(query.getAssignee()));
            wrapper.eq(CallTicketDO::getAssigneeGroup, query.getAssigneeGroup(), !Fc.isNull(query.getAssigneeGroup()));
            if (Boolean.TRUE.equals(query.getOverdue())) {
                // 已关闭、已作废都是终态，不再算逾期
                wrapper.ne(CallTicketDO::getStatus, STATUS_CLOSED)
                        .ne(CallTicketDO::getStatus, STATUS_CANCELLED)
                        .lt(CallTicketDO::getDeadline, new Date());
            }
        }
        wrapper.orderBy(CallTicketDO::getCreateTime, false);
        Pg<CallTicketDO> source = ticketDao.getMapper()
                .pageAs(PaginationContext.page(), wrapper, CallTicketDO.class);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    /**
     * 按人收窄工单可见范围。默认 all（管理员要看全盘），坐席自己切"我的/我们组"。
     *
     * <p>用原生 SQL 拼而不是 Lambda 嵌套：OR 里再套 IN + IS NULL，
     * Lambda 版本要写两层 or 再嵌 and，读的人得在脑子里跑一遍括号，不如直接看清条件。</p>
     */
    private void applyScope(QueryWrapper wrapper, TicketQueryVO query) {
        String scope = query.getScope();
        Long operatorId = query.getOperatorId();
        if (Fc.isBlank(scope) || "all".equalsIgnoreCase(scope) || Fc.isNull(operatorId)) {
            return;
        }
        List<Long> myGroups = myGroupIds(operatorId);
        Object[] groupArgs = myGroups.toArray();
        String inList = myGroups.isEmpty() ? null : String.join(", ",
                java.util.Collections.nCopies(myGroups.size(), "?"));
        if ("mine".equalsIgnoreCase(scope)) {
            // 我负责的单子 + 我所在组里还没人认领的单子
            if (myGroups.isEmpty()) {
                wrapper.eq(CallTicketDO::getAssignee, operatorId);
                return;
            }
            Object[] args = new Object[groupArgs.length + 1];
            args[0] = operatorId;
            System.arraycopy(groupArgs, 0, args, 1, groupArgs.length);
            wrapper.and("(assignee = ? or (assignee_group in (" + inList + ") and assignee is null))", args);
            return;
        }
        if ("group".equalsIgnoreCase(scope)) {
            if (myGroups.isEmpty()) {
                // 没绑坐席或不在任何组：这个范围里一张单都不该看见
                wrapper.and("1 = 0");
                return;
            }
            wrapper.and("(assignee_group in (" + inList + ") and assignee is null)", groupArgs);
        }
    }

    /**
     * 操作人所在技能组：用户 → 绑定的坐席 → 坐席加入的技能组。
     */
    private List<Long> myGroupIds(Long operatorId) {
        List<CallSeatDO> seats = seatDao.listByUserId(operatorId);
        Set<Long> groupIds = new HashSet<>();
        for (CallSeatDO seat : seats) {
            if (Fc.isNull(seat.getId())) {
                continue;
            }
            for (CallSeatSkillDO rel : seatSkillDao.listBySeat(seat.getId())) {
                if (!Fc.isNull(rel.getSkillId())) {
                    groupIds.add(rel.getSkillId());
                }
            }
        }
        return new java.util.ArrayList<>(groupIds);
    }

    public TicketDetailVO detail(Long id) {
        CallTicketDO ticket = require(id);
        TicketDetailVO vo = new TicketDetailVO();
        vo.setTicket(toVO(ticket));
        if (Fc.notNull(ticket.getCustomerId())) {
            CustomerVO customer = customerService.toVO(customerDao.getById(ticket.getCustomerId()));
            vo.setCustomer(customer);
        }
        List<CallTicketLogDO> logs = logDao.list(Wrappers.getQueryWrapper()
                .eq(CallTicketLogDO::getTicketId, id)
                .orderBy(CallTicketLogDO::getCreateTime, true));
        vo.setLogs(logs.stream().map(this::toVO).toList());
        return vo;
    }

    /**
     * 刚落库的工单回读一次再转出参：建单响应里也要带上库里的 {@code createTime}。
     * 查不到（例如单测里只 mock 了 save）就退回入参实体，接口不因转换而失败。
     */
    private TicketVO toSavedVO(CallTicketDO ticket) {
        if (ticket == null || Fc.isNull(ticket.getId())) {
            return toVO(ticket);
        }
        CallTicketDO fresh = ticketDao.getById(ticket.getId());
        return toVO(fresh != null ? fresh : ticket);
    }

    /** 工单出参：只带页面要用的字段，基类内部口径一律不进 VO */
    private TicketVO toVO(CallTicketDO entity) {
        if (entity == null) {
            return null;
        }
        TicketVO vo = new TicketVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    /** 流转记录出参：同上，只带业务字段 */
    private TicketLogVO toVO(CallTicketLogDO entity) {
        if (entity == null) {
            return null;
        }
        TicketLogVO vo = new TicketLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    /**
     * 扫一遍超时未关闭的工单，给当前处理人（没人处理就给创建人）发催办。
     *
     * <p>定时任务线程没有租户上下文，跨租户扫描要临时关掉租户条件；通知本身按唯一键幂等，
     * 同一张单对同一个人只发一次，反复扫不会刷屏。</p>
     */
    @Scheduled(fixedDelayString = "${itxinfei-callcenter.ticket.overdue-scan-ms:1800000}",
            initialDelayString = "${itxinfei-callcenter.ticket.overdue-initial-ms:60000}")
    @SchedulerLock(name = "CallTicketService#scanOverdue")
    public void scanOverdue() {
        try {
            List<CallTicketDO> overdue = TenantManager.withoutTenantCondition(() ->
                    ticketDao.list(Wrappers.getQueryWrapper()
                            .ne(CallTicketDO::getStatus, STATUS_CLOSED)
                            .ne(CallTicketDO::getStatus, STATUS_CANCELLED)
                            .isNotNull(CallTicketDO::getDeadline)
                            .lt(CallTicketDO::getDeadline, new Date())
                            .limit(200)));
            for (CallTicketDO ticket : overdue) {
                Long receiver = Fc.notNull(ticket.getAssignee()) ? ticket.getAssignee() : ticket.getCreator();
                if (Fc.isNull(receiver)) {
                    continue;
                }
                notifyService.send(receiver, INotifyService.TYPE_OVERDUE,
                        "工单超时未关闭：" + ticket.getTitle(),
                        "工单 " + ticket.getTicketNo() + " 已超过 SLA 截止时间，请尽快处理或说明原因。",
                        ticket.getId());
            }
        } catch (Exception exception) {
            log.error("[Ticket] SLA 超时扫描失败", exception);
        }
    }

    /**
     * 建单时挂客户档案：显式传了就用它，没传就按号码查已有档案自动带。
     */
    private Long resolveCustomerId(Long customerId, String phone) {
        if (Fc.notNull(customerId) && customerId > 0) {
            return customerId;
        }
        if (Fc.isBlank(phone)) {
            return null;
        }
        CallCustomerDO customer = customerDao.getByPhone(phone);
        return customer == null ? null : customer.getId();
    }

    /**
     * 组内绑了系统用户的坐席 ID：派给组要给全组发待认领军知。
     */
    private List<Long> groupUserIds(Long groupId) {
        List<Long> seatIds = seatSkillDao.listBySkill(groupId).stream()
                .map(CallSeatSkillDO::getSeatId)
                .filter(seatId -> Fc.notNull(seatId) && seatId > 0)
                .distinct().toList();
        if (seatIds.isEmpty()) {
            return List.of();
        }
        return seatDao.list(Wrappers.getQueryWrapper().in(CallSeatDO::getId, seatIds)).stream()
                .map(CallSeatDO::getUserId)
                .filter(userId -> Fc.notNull(userId) && userId > 0)
                .distinct().toList();
    }

    /**
     * 把 SLA 截止拼进通知内容；历史数据 deadline 可能为空，不能直接格式化。
     */
    private String deadlineText(String prefix, Date deadline) {
        return deadline == null ? prefix : prefix + "，SLA 截止 " + DateUtil.formatDateTime(deadline);
    }

    /**
     * 组内认领校验：操作人绑定的坐席必须在这个处理组里。
     *
     * <p>为什么找不到绑定就放行：坐席和系统用户是两层数据（坐席只管分机、人是登录账号），
     * 老数据里大量坐席没绑用户。这时候掐死校验会让建单的人自己都认领不了，
     * 比"不校验"更糟。所以能判定就拦，判不了就放行并留日志，等坐席绑了用户自动生效。</p>
     */
    private void assertGroupMember(CallTicketDO ticket, Long operator) {
        Long groupId = ticket.getAssigneeGroup();
        if (Fc.isNull(groupId)) {
            return;
        }
        List<CallSeatDO> mySeats = seatDao.listByUserId(operator);
        if (mySeats.isEmpty()) {
            log.info("操作人未绑定坐席，无法判定处理组归属，放行认领：ticket={}, operator={}",
                    ticket.getTicketNo(), operator);
            return;
        }
        Set<Long> mySeatIds = new HashSet<>();
        mySeats.forEach(seat -> {
            if (!Fc.isNull(seat.getId())) {
                mySeatIds.add(seat.getId());
            }
        });
        List<CallSeatSkillDO> members = seatSkillDao.listBySkill(groupId);
        boolean inGroup = members.stream().anyMatch(rel -> mySeatIds.contains(rel.getSeatId()));
        CallcenterAssert.isTrue(inGroup, CallcenterError.Business,
                "你不属于该处理组，不能认领这张工单；请让组内成员处理，或由管理员改派");
    }

    private CallTicketDO require(Long id) {
        CallTicketDO ticket = id == null ? null : ticketDao.getById(id);
        CallcenterAssert.notNull(ticket, CallcenterError.Business, "工单不存在");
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
