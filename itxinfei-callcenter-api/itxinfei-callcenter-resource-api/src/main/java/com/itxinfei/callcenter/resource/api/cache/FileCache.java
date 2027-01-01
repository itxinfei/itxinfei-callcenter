package com.itxinfei.callcenter.resource.api.cache;

import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.SpringUtil;
import com.itxinfei.callcenter.resource.api.dto.FileDTO;
import com.itxinfei.callcenter.resource.api.feign.FileClient;


/**
 * 文件缓存
 *
 * @author itxinfei（心飞为你飞）
 */
public class FileCache {

    private static final FileClient FILE_CLIENT;

    static {
        FILE_CLIENT = SpringUtil.getBean(FileClient.class);
    }

    public static FileDTO getFileDetail(Long id) {
        return CacheUtil.get(CacheNames.FILE_KEY,CacheNames.FILE_BASE_KEY, id,() -> {
            R<FileDTO> r = FILE_CLIENT.getFileDetail(id);
            return r.getData();
        });
    }
}
