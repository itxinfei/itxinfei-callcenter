package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.thread.ThreadUtil;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallTransferInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CallInfoMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.itxinfei.callcenter.aster.service.ICallInfoService;
import com.itxinfei.callcenter.aster.service.IRecordTranscriptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionHolder;
import org.redisson.api.RedissonClient;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.concurrent.TimeUnit;

import static com.itxinfei.callcenter.common.constants.CacheNames.RECORD_ID_KEY;
import static com.itxinfei.callcenter.common.constants.CacheNames.RECORD_UPLOADED_KEY;

@Slf4j
@Service
@RequiredArgsConstructor
public class CallInfoServiceImpl extends BaseServiceImpl<CallInfoMapper, CallInfoDO> implements ICallInfoService {

    private final CallInfoDao callInfoDao;
    private final CallTransferInfoDao callTransferInfoDao;
    private final RedissonClient redissonClient;
    private final SqlSessionFactory sqlSessionFactory;
    private final IRecordTranscriptService recordTranscriptService;

    /** 等待录音关联记录出现的轮询间隔（ms） */
    private static final long FILE_ASSOCIATE_POLL_MS = 250L;
    /** 等待录音关联记录出现的总超时（ms）：转接录音上传与 TRANSFER_RECORD_ID 变量回写存在竞态，此为兜底上限 */
    private static final long FILE_ASSOCIATE_WAIT_MS = 5_000L;
    /** 录音已落存储标记的保留时长（天）：覆盖补传脚本重跑窗口，过期后判重失效 */
    private static final long RECORD_UPLOADED_TTL_DAYS = 7L;

    @Override
    public Long getUploadedFileId(String recordId) {
        if (Fc.isBlank(recordId)) {
            return null;
        }
        Object value = redissonClient.getMapCache(RECORD_UPLOADED_KEY).get(recordId);
        return value == null ? null : Convert.toLong(value, null);
    }

    @Async("recordExecutor")
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void saveFile(Long fileId, String recordId) {
        if (Fc.isNull(fileId)) {
            return;
        }

        redissonClient.getMapCache(RECORD_ID_KEY).put(recordId, fileId, 1, TimeUnit.HOURS);
        // 对象已经落存储这件事本身不可逆，先打标记；即使后面回写超时，重复上传也会被挡住
        redissonClient.getMapCache(RECORD_UPLOADED_KEY).put(recordId, fileId, RECORD_UPLOADED_TTL_DAYS, TimeUnit.DAYS);

        long deadline = System.currentTimeMillis() + FILE_ASSOCIATE_WAIT_MS;
        while (true) {
            // 每轮查询前清空一级缓存，确保重新打库读到 varSetEvent 稍后写入的占位记录
            SqlSessionHolder holder = (SqlSessionHolder) TransactionSynchronizationManager.getResource(sqlSessionFactory);
            if (holder != null) {
                holder.getSqlSession().clearCache();
            }

            Boolean associated = TenantBroker.noneAs(() -> {
                CallInfoDO callInfo = callInfoDao.getOneByField(CallInfoDO::getFileId, recordId);
                if (Fc.notNull(callInfo)) {
                    callInfo.setFileId(Fc.toStr(fileId));
                    callInfoDao.updateById(callInfo);
                    // 录音已落存储，异步触发转写（内部幂等：已有对话文本或已成功转写的通话会跳过）
                    recordTranscriptService.trigger(callInfo.getId(), fileId);
                    return Boolean.TRUE;
                }


                CallTransferInfoDO transfer = callTransferInfoDao.getOneByField(CallTransferInfoDO::getFileId, recordId);
                if (Fc.notNull(transfer)) {
                    transfer.setFileId(Fc.toStr(fileId));
                    callTransferInfoDao.updateById(transfer);
                    // 转接段录音同样触发转写，归属到主通话；已有对话文本的 AI 通话内部会跳过
                    if (Fc.notNull(transfer.getCallInfoId())) {
                        recordTranscriptService.trigger(transfer.getCallInfoId(), fileId);
                    }
                    return Boolean.TRUE;
                }
                return Boolean.FALSE;
            });
            if (Boolean.TRUE.equals(associated)) {
                return;
            }
            if (System.currentTimeMillis() >= deadline) {
                log.warn("录音回写超时，未找到关联记录==recordId={}, fileId={}", recordId, fileId);
                return;
            }
            ThreadUtil.sleep(FILE_ASSOCIATE_POLL_MS);
        }
    }

}
