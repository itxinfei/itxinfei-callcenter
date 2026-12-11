package com.itxinfei.xfhj.resource.service.file;

import com.itxinfei.xfhj.common.enums.OssCategoryEnum;
import com.itxinfei.xfhj.resource.dbs.dao.ResourceFileDao;
import com.itxinfei.xfhj.resource.dbs.dao.ResourceOssDao;
import com.itxinfei.xfhj.resource.dbs.entity.ResourceOss;
import com.itxinfei.xfhj.resource.service.file.storage.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.itxinfei.xfhj.platform.exception.XfhjError;
import com.itxinfei.xfhj.platform.exception.XfhjAssert;
import com.itxinfei.xfhj.platform.util.Fc;

import java.util.Map;

import static com.itxinfei.xfhj.common.constants.ServiceCodeConstants.INVALID_STORAGE_TYPE;


/**
 * 文件操作构建器
 * <p>
 * 用于获取不同类型的文件操作实现类
 * </p>
 *
 * @author mr.g
 */
@Component
@RequiredArgsConstructor
public class FileOperateBuilder {

    /**
     * FileUpload缓存池
     */
    private final Map<String, FileOperate> uploadPool;
    private final ResourceFileDao resourceFileDao;
    private final ResourceOssDao resourceOssDao;

    /**
     * 获取文件操作实现类
     *
     * @author mr.g
     * @param storageType 存储类型
     * @return FileOperate 文件操作实现类
     */
    public synchronized FileOperate getBuilder(String storageType) {
        FileOperate fileUpload = uploadPool.get(storageType);

        if (Fc.isEmpty(fileUpload)){
            ResourceOss resourceOss = resourceOssDao.getDefaultByCode(storageType);
            XfhjAssert.notNull(resourceOss, XfhjError.Arg, INVALID_STORAGE_TYPE);
            switch (OssCategoryEnum.getEnum(resourceOss.getCategory())){
                case SERVER:
                    fileUpload = new ServerFileOperate(resourceOss, resourceFileDao);
                    uploadPool.put(resourceOss.getCode(), fileUpload);
                    break;
                case FASTDFS:
                    fileUpload = new FastDfsFileOperate(resourceOss, resourceFileDao);
                    uploadPool.put(resourceOss.getCode(), fileUpload);
                    break;
                case ALI:
                    fileUpload = new OssAliFileOperate(resourceOss, resourceFileDao);
                    uploadPool.put(resourceOss.getCode(), fileUpload);
                    break;
                case QN:
                    fileUpload = new OssQnFileOperate(resourceOss, resourceFileDao);
                    uploadPool.put(resourceOss.getCode(), fileUpload);
                    break;
                case AWS:
                    fileUpload = new OssAwsFileOperate(resourceOss, resourceFileDao);
                    uploadPool.put(resourceOss.getCode(), fileUpload);
                    break;
                default:
                    break;
            }
        }

        XfhjAssert.notNull(fileUpload, XfhjError.Arg,INVALID_STORAGE_TYPE);
        return fileUpload;
    }

    /**
     * 删除指定类型的存储实现
     *
     * @author mr.g
     * @param storageType 存储类型
     */
    public void removeBuilder(String storageType) {
        uploadPool.remove(storageType);
    }
}
