package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.NumberPoolTypeEnum;
import com.itxinfei.callcenter.aster.constants.NumberTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallNumberDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallNumberPoolCursorDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallNumberPoolDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.CallNumberPoolRelDao;
import com.itxinfei.callcenter.aster.dbs.dao.number.mapper.CallNumberPoolMapper;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberDO;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberPoolCursorDO;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberPoolDO;
import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberPoolRelDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolNextVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolRelAssignVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolRelVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolVO;
import com.itxinfei.callcenter.aster.service.ICallNumberPoolService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 号码池服务实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallNumberPoolServiceImpl extends BaseServiceImpl<CallNumberPoolMapper, CallNumberPoolDO> implements ICallNumberPoolService {

    /**
     * 轮询取号的重试上限。每次失败都基于最新游标重算，正常竞争一两轮就能取到；
     * 连续失败说明并发异常，直接报错让调用方重试，不在数据库上忙等。
     */
    private static final int CURSOR_RETRY_TIMES = 5;

    /**
     * 号码权重区间，权重为 0 会让加权随机退化成「只取第一个」，因此下限取 1
     */
    private static final int MIN_WEIGHT = 1;
    private static final int MAX_WEIGHT = 100;

    private final CallNumberPoolDao callNumberPoolDao;
    private final CallNumberPoolRelDao callNumberPoolRelDao;
    private final CallNumberPoolCursorDao callNumberPoolCursorDao;
    private final CallNumberDao callNumberDao;

    @Override
    public Pg<NumberPoolVO> page(NumberPoolQueryVO query) {
        Pg<CallNumberPoolDO> source = callNumberPoolDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public NumberPoolVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallNumberPoolDO pool) {
        CallcenterAssert.notTrue(callNumberPoolDao.existsName(pool.getName(), null), CallcenterError.Business, "号码池名称已存在");
        if (Fc.isNull(pool.getType())) {
            pool.setType(NumberPoolTypeEnum.RANDOM);
        }
        if (Fc.isNull(pool.getEnabled())) {
            pool.setEnabled(Boolean.TRUE);
        }
        return save(pool);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePool(CallNumberPoolDO pool) {
        CallcenterAssert.notNull(pool.getId(), CallcenterError.Business, "号码池ID不能为空");
        CallcenterAssert.notNull(getById(pool.getId()), CallcenterError.Business, "号码池不存在");
        CallcenterAssert.notTrue(callNumberPoolDao.existsName(pool.getName(), pool.getId()), CallcenterError.Business, "号码池名称已存在");
        return updateById(pool);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "号码池不存在");
        callNumberPoolRelDao.removeByPool(id);
        callNumberPoolCursorDao.removeByPool(id);
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallNumberPoolDO pool = getById(id);
        CallcenterAssert.notNull(pool, CallcenterError.Business, "号码池不存在");
        pool.setEnabled(enabled);
        return updateById(pool);
    }

    @Override
    public List<NumberPoolVO> listEnabled() {
        return callNumberPoolDao.listEnabled().stream().map(this::toVO).toList();
    }

    @Override
    public List<NumberPoolRelVO> listNumbers(Long poolId) {
        List<CallNumberPoolRelDO> relations = callNumberPoolRelDao.listByPool(poolId);
        if (relations.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> numberIds = relations.stream().map(CallNumberPoolRelDO::getNumberId).collect(Collectors.toList());
        List<CallNumberDO> numbers = callNumberDao.list(Wrappers.getQueryWrapper().in(CallNumberDO::getId, numberIds));
        Map<Long, CallNumberDO> numberMap = numbers.stream().collect(Collectors.toMap(CallNumberDO::getId, number -> number));
        List<NumberPoolRelVO> result = new ArrayList<>(relations.size());
        for (CallNumberPoolRelDO relation : relations) {
            CallNumberDO number = numberMap.get(relation.getNumberId());
            if (Fc.isNull(number)) {
                // 号码已删除但关系残留，跳过
                continue;
            }
            NumberPoolRelVO vo = new NumberPoolRelVO();
            vo.setNumberId(number.getId());
            vo.setPhone(number.getPhone());
            vo.setType(Fc.isNull(number.getType()) ? null : number.getType().getValue());
            vo.setArea(number.getArea());
            vo.setWeight(relation.getWeight());
            vo.setEnabled(number.getEnabled());
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean assignNumbers(Long poolId, List<NumberPoolRelAssignVO> numbers) {
        CallcenterAssert.notNull(getById(poolId), CallcenterError.Business, "号码池不存在");
        callNumberPoolRelDao.removeByPool(poolId);
        if (Fc.isNull(numbers) || numbers.isEmpty()) {
            return Boolean.TRUE;
        }
        Set<Long> assigned = new HashSet<>();
        for (NumberPoolRelAssignVO item : numbers) {
            CallcenterAssert.notNull(item, CallcenterError.Business, "号码分配参数不能为空");
            CallcenterAssert.notNull(item.getNumberId(), CallcenterError.Business, "号码ID不能为空");
            CallcenterAssert.isTrue(assigned.add(item.getNumberId()), CallcenterError.Business,
                    "同一个号码不能重复分配：" + item.getNumberId());
            int weight = Fc.isNull(item.getWeight()) ? 1 : item.getWeight();
            CallcenterAssert.isTrue(weight >= MIN_WEIGHT && weight <= MAX_WEIGHT, CallcenterError.Business,
                    "权重需在 " + MIN_WEIGHT + "-" + MAX_WEIGHT + " 之间：" + item.getNumberId());
            CallcenterAssert.notNull(callNumberDao.getById(item.getNumberId()), CallcenterError.Business, "号码不存在：" + item.getNumberId());
            CallNumberPoolRelDO relation = new CallNumberPoolRelDO()
                    .setPoolId(poolId)
                    .setNumberId(item.getNumberId())
                    .setWeight(weight);
            callNumberPoolRelDao.save(relation);
        }
        return Boolean.TRUE;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeNumber(Long poolId, Long numberId) {
        return callNumberPoolRelDao.remove(Wrappers.getQueryWrapper()
                .eq(CallNumberPoolRelDO::getPoolId, poolId)
                .eq(CallNumberPoolRelDO::getNumberId, numberId));
    }

    @Override
    public NumberPoolNextVO next(Long poolId, Integer type) {
        CallNumberPoolDO pool = getById(poolId);
        CallcenterAssert.notNull(pool, CallcenterError.Business, "号码池不存在");
        CallcenterAssert.isTrue(Boolean.TRUE.equals(pool.getEnabled()), CallcenterError.Business, "号码池已停用");

        CallcenterAssert.isTrue(Fc.isNull(type)
                        || type == NumberTypeEnum.CALLER.getValue()
                        || type == NumberTypeEnum.CALLEE.getValue(),
                CallcenterError.Business, "号码类型只能是 1（主叫显号）或 2（被叫显号）");
        Integer numberType = Fc.isNull(type) ? NumberTypeEnum.CALLER.getValue() : type;
        List<CallNumberPoolRelDO> relations = callNumberPoolRelDao.listByPool(poolId);
        CallcenterAssert.notTrue(relations.isEmpty(), CallcenterError.Business, "号码池内没有号码");

        List<Long> numberIds = relations.stream().map(CallNumberPoolRelDO::getNumberId).collect(Collectors.toList());
        List<CallNumberDO> numbers = callNumberDao.list(Wrappers.getQueryWrapper()
                .in(CallNumberDO::getId, numberIds)
                .eq(CallNumberDO::getEnabled, Boolean.TRUE)
                .eq(CallNumberDO::getType, numberType)
                .orderBy(CallNumberDO::getId, true));
        CallcenterAssert.notTrue(numbers.isEmpty(), CallcenterError.Business, "号码池内没有可用号码");

        CallNumberDO picked;
        if (NumberPoolTypeEnum.ROUND_ROBIN.equals(pool.getType())) {
            picked = nextByRoundRobin(poolId, numbers);
        } else {
            picked = weightedRandom(numbers, relations);
        }

        NumberPoolNextVO vo = new NumberPoolNextVO();
        vo.setNumberId(picked.getId());
        vo.setPhone(picked.getPhone());
        vo.setArea(picked.getArea());
        vo.setPoolId(poolId);
        vo.setPoolType(Fc.isNull(pool.getType()) ? NumberPoolTypeEnum.RANDOM.getValue() : pool.getType().getValue());
        return vo;
    }

    /**
     * 轮询取号：游标用条件更新（CAS）推进，只允许「读到的旧值仍等于当前值」时写入，
     * 并发请求里只有一个能推进成功，其余重读游标后取下一个号码。
     * <p>
     * 不用事务包住整个过程：CAS 语句本身原子，重试必须看到其他请求已提交的游标值，
     * 包在同一个事务里会读到旧快照，重试不会成功。
     *
     * @param poolId  号码池ID
     * @param numbers 已按ID升序排列的可用号码
     * @return 本次取到的号码
     */
    private CallNumberDO nextByRoundRobin(Long poolId, List<CallNumberDO> numbers) {
        for (int attempt = 1; attempt <= CURSOR_RETRY_TIMES; attempt++) {
            CallNumberPoolCursorDO cursor = callNumberPoolCursorDao.getByPool(poolId);
            long expected = Fc.isNull(cursor) || Fc.isNull(cursor.getLastNumberId()) ? 0L : cursor.getLastNumberId();
            CallNumberDO picked = pickAfter(numbers, expected);
            if (picked.getId() == expected) {
                // 池内只有一个号码，游标已经指向它，推进没有意义
                return picked;
            }
            if (Fc.isNull(cursor)) {
                try {
                    callNumberPoolCursorDao.save(new CallNumberPoolCursorDO()
                            .setPoolId(poolId)
                            .setLastNumberId(picked.getId()));
                    return picked;
                } catch (DataIntegrityViolationException exception) {
                    // 并发创建游标：唯一键冲突说明别的请求已经建好，重读后重试
                    log.debug("号码池游标并发创建冲突，重试：poolId={}, attempt={}", poolId, attempt);
                }
            } else if (callNumberPoolCursorDao.claimLastNumber(poolId, expected, picked.getId())) {
                return picked;
            } else {
                log.debug("号码池游标已被其他请求推进，重试：poolId={}, attempt={}", poolId, attempt);
            }
        }
        CallcenterAssert.isTrue(Boolean.FALSE, CallcenterError.Business, "号码池取号繁忙，请稍后重试");
        return null;
    }

    /**
     * 取游标之后的第一个号码，没有则回绕到最小号码
     */
    private CallNumberDO pickAfter(List<CallNumberDO> numbers, long cursorValue) {
        return numbers.stream()
                .filter(number -> number.getId() > cursorValue)
                .findFirst()
                .orElse(numbers.get(0));
    }

    /**
     * 按权重随机取号，权重来自池-号码关系
     */
    private CallNumberDO weightedRandom(List<CallNumberDO> numbers, List<CallNumberPoolRelDO> relations) {
        Map<Long, Integer> weightMap = relations.stream().collect(Collectors.toMap(
                CallNumberPoolRelDO::getNumberId,
                relation -> Fc.isNull(relation.getWeight()) ? 1 : Math.max(relation.getWeight(), MIN_WEIGHT),
                (left, right) -> left));
        int totalWeight = 0;
        for (CallNumberDO number : numbers) {
            totalWeight += weightMap.getOrDefault(number.getId(), 1);
        }
        if (totalWeight <= 0) {
            return numbers.get(0);
        }
        int offset = ThreadLocalRandom.current().nextInt(totalWeight);
        for (CallNumberDO number : numbers) {
            offset -= weightMap.getOrDefault(number.getId(), 1);
            if (offset < 0) {
                return number;
            }
        }
        return numbers.get(numbers.size() - 1);
    }

    /**
     * 详情链路统一走这里：既给控制器出 VO，也保证内部校验失败时报的是同一句业务提示。
     */
    private CallNumberPoolDO loadById(Long id) {
        CallNumberPoolDO pool = getById(id);
        CallcenterAssert.notNull(pool, CallcenterError.Business, "号码池不存在");
        return pool;
    }

    private NumberPoolVO toVO(CallNumberPoolDO pool) {
        NumberPoolVO vo = new NumberPoolVO();
        BeanUtils.copyProperties(pool, vo);
        return vo;
    }
}
