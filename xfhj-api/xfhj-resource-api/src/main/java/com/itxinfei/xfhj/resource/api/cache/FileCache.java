package com.itxinfei.xfhj.resource.api.cache;

import com.itxinfei.xfhj.common.constants.CacheNames;
import com.itxinfei.xfhj.platform.redis.cache.CacheUtil;
import com.itxinfei.xfhj.platform.rsp.R;
import com.itxinfei.xfhj.platform.util.SpringUtil;
import com.itxinfei.xfhj.resource.api.dto.FileDTO;
import com.itxinfei.xfhj.resource.api.feign.FileClient;


/**
 * 文件缓存
 *
 * @author mr.g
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
