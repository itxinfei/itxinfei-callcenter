package com.itxinfei.callcenter.resource.service.file.storage;

import cn.hutool.core.io.FileTypeUtil;
import cn.hutool.core.io.IoUtil;
import com.itxinfei.callcenter.common.enums.OssCategoryEnum;
import com.itxinfei.callcenter.resource.dbs.dao.ResourceFileDao;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceFile;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceOss;
import com.itxinfei.callcenter.resource.service.file.FileOperate;
import com.itxinfei.callcenter.resource.service.file.properties.FileProperties;
import com.itxinfei.callcenter.resource.utils.FileDfsUtil;
import lombok.RequiredArgsConstructor;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.*;
import java.io.IOException;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.FILE_NOT_EXIST;


/**
 * FastDFS文件操作实现
 * <p>
 * 使用FastDFS分布式文件系统进行文件存储的实现类
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 * @since 2020-07-28
 */
@RequiredArgsConstructor
public class FastDfsFileOperate implements FileOperate {

	private final ResourceOss resourceOss;
	private final ResourceFileDao resourceFileDao;
	private final FileProperties fileProperties;


	@Override
	public ResourceFile upload(byte[] bytes, String name, Long size, Long groupId) {
		String type = FileTypeUtil.getType(IoUtil.toStream(bytes), name);

		String dfsPath = FileDfsUtil.upload(bytes, size, type);
		ResourceFile file = new ResourceFile();
		file.setFileType(type);
		file.setFileSize(size);
		file.setId(Fc.randomSnowFlakeId());
		file.setMark(DesUtil.encrypt(Fc.toStr(file.getId()), fileProperties.getDesKey()));
		file.setStorageType(OssCategoryEnum.FASTDFS.name());
		file.setPath(dfsPath);
		file.setName(name);
		file.setGroupId(groupId);

		try {
			if (!resourceFileDao.save(file)){
				FileDfsUtil.deleteFile(dfsPath);
				return null;
			}
		}catch (Exception e){
			FileDfsUtil.deleteFile(dfsPath);
			return null;
		}

		return file;
	}

	@Override
	public Boolean download(ResourceFile coreFile) throws IOException {
		CallcenterAssert.notEmpty(coreFile.getPath(), CallcenterError.NotFind, FILE_NOT_EXIST);
		byte[] bytes = FileDfsUtil.downloadFile(coreFile.getPath());
		return FileUtil.download(bytes, WebUtil.getResponse(), coreFile.getName());
	}

	@Override
	public byte[] getByte(ResourceFile coreFile) {
		CallcenterAssert.notEmpty(coreFile.getPath(), CallcenterError.NotFind, FILE_NOT_EXIST);
		return FileDfsUtil.downloadFile(coreFile.getPath());
	}

	@Override
	public Boolean deleteFile(ResourceFile coreFile) {
		CallcenterAssert.notEmpty(coreFile.getPath(), CallcenterError.NotFind, FILE_NOT_EXIST);
		return FileDfsUtil.deleteFile(coreFile.getPath());
	}

	/**
	 * 获取文件外链
	 *
	 * @param coreFile 文件实体
	 * @return String 文件外链地址
	 * @author itxinfei（心飞为你飞）
	 * @since 2020-07-28
	 */
	@Override
	public String getUrl(ResourceFile coreFile) {
		String domain = StringUtil.removeAllSuffix(resourceOss.getExternalAddress(), StringPool.SLASH);
		return domain+coreFile.getPath();
	}
}
