package com.qidiangk.smart.aster.service.impl;

import com.qidiangk.smart.aster.constants.NumberPoolTypeEnum;
import com.qidiangk.smart.aster.dbs.dao.number.CallNumberDao;
import com.qidiangk.smart.aster.dbs.dao.number.CallNumberPoolDao;
import com.qidiangk.smart.aster.dbs.dao.number.CallNumberPoolRelDao;
import com.qidiangk.smart.aster.dbs.dao.number.mapper.CallNumberPoolMapper;
import com.qidiangk.smart.aster.dbs.entity.number.CallNumberDO;
import com.qidiangk.smart.aster.dbs.entity.number.CallNumberPoolDO;
import com.qidiangk.smart.aster.dbs.entity.number.CallNumberPoolRelDO;
import com.qidiangk.smart.aster.pojo.vo.number.NumberPoolQueryVO;
import com.qidiangk.smart.aster.pojo.vo.number.NumberPoolRelAssignVO;
import com.qidiangk.smart.aster.pojo.vo.number.NumberPoolRelVO;
import com.qidiangk.smart.aster.service.ICallNumberPoolService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.jpower.core.dbs.service.impl.BaseServiceImpl;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.exception.enums.JpowerError;
import top.jpower.core.exception.throwable.JpowerAssert;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 号码池服务实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallNumberPoolServiceImpl extends BaseServiceImpl<CallNumberPoolMapper, CallNumberPoolDO> implements ICallNumberPoolService {

    private final CallNumberPoolDao callNumberPoolDao;
    private final CallNumberPoolRelDao callNumberPoolRelDao;
    private final CallNumberDao callNumberDao;

    @Override
    public Pg<CallNumberPoolDO> page(NumberPoolQueryVO query) {
        return callNumberPoolDao.page(query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallNumberPoolDO pool) {
        JpowerAssert.notTrue(callNumberPoolDao.existsName(pool.getName(), null), JpowerError.Business, "号码池名称已存在");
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
        JpowerAssert.notNull(pool.getId(), JpowerError.Business, "号码池ID不能为空");
        JpowerAssert.notNull(getById(pool.getId()), JpowerError.Business, "号码池不存在");
        JpowerAssert.notTrue(callNumberPoolDao.existsName(pool.getName(), pool.getId()), JpowerError.Business, "号码池名称已存在");
        return updateById(pool);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        JpowerAssert.notNull(getById(id), JpowerError.Business, "号码池不存在");
        callNumberPoolRelDao.removeByPool(id);
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        JpowerAssert.notNull(enabled, JpowerError.Business, "启用状态不能为空");
        CallNumberPoolDO pool = getById(id);
        JpowerAssert.notNull(pool, JpowerError.Business, "号码池不存在");
        pool.setEnabled(enabled);
        return updateById(pool);
    }

    @Override
    public List<CallNumberPoolDO> listEnabled() {
        return callNumberPoolDao.listEnabled();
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
        JpowerAssert.notNull(getById(poolId), JpowerError.Business, "号码池不存在");
        callNumberPoolRelDao.removeByPool(poolId);
        if (Fc.isNull(numbers) || numbers.isEmpty()) {
            return Boolean.TRUE;
        }
        for (NumberPoolRelAssignVO item : numbers) {
            JpowerAssert.notNull(callNumberDao.getById(item.getNumberId()), JpowerError.Business, "号码不存在：" + item.getNumberId());
            CallNumberPoolRelDO relation = new CallNumberPoolRelDO()
                    .setPoolId(poolId)
                    .setNumberId(item.getNumberId())
                    .setWeight(Fc.isNull(item.getWeight()) ? 1 : item.getWeight());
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
}
