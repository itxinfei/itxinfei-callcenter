package com.itxinfei.callcenter.resource.service.file.storage;

import cn.hutool.core.io.FileTypeUtil;
import cn.hutool.core.util.IdUtil;
import com.itxinfei.callcenter.common.enums.OssCategoryEnum;
import com.itxinfei.callcenter.resource.dbs.dao.ResourceFileDao;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceFile;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceOss;
import com.itxinfei.callcenter.resource.service.file.FileOperate;
import com.itxinfei.callcenter.resource.service.file.properties.FileProperties;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.*;

import java.io.File;
import java.io.IOException;
import java.util.Optional;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.*;


/**
 * 服务器文件操作实现
 * <p>
 * 将文件保存到本地服务器的文件操作实现类
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 * @since 2020-07-28
 */
@RequiredArgsConstructor
public class ServerFileOperate implements FileOperate {

	private final ResourceOss resourceOss;
	private final ResourceFileDao resourceFileDao;
	private final FileProperties fileProperties;

	@Override
	public ResourceFile upload(byte[] bytes, String name, Long size, Long groupId) {
		CallcenterAssert.notEmpty(resourceOss.getBucketName(), CallcenterError.Unknown,FILE_SAVE_PATH_NOT_CONFIG);

		File saveFile = FileUtil.saveFile(bytes, IdUtil.objectId(), resourceOss.getBucketName());

		ResourceFile coreFile = new ResourceFile();
		coreFile.setPath(saveFile.getAbsolutePath());
		coreFile.setName(name);
		coreFile.setStorageType(OssCategoryEnum.SERVER.name());
		coreFile.setFileType(FileTypeUtil.getType(saveFile));
		coreFile.setFileSize(size);
		coreFile.setId(Fc.randomSnowFlakeId());
		coreFile.setMark(DesUtil.encrypt(Fc.toStr(coreFile.getId()), fileProperties.getDesKey()));
		coreFile.setGroupId(groupId);

		try {
			if (!resourceFileDao.save(coreFile)){
				FileUtil.deleteFile(saveFile);
				return null;
			}
		}catch (Exception e){
			FileUtil.deleteFile(saveFile);
			return null;
		}


		return coreFile;
	}

	@Override
	public Boolean download(ResourceFile coreFile) throws IOException {
		String path = coreFile.getPath();
		if(StringUtils.isBlank(path)) {
			WebUtil.getResponse().setHeader("iserror", "true");
			CallcenterAssert.createException(CallcenterError.NotFind, FILE_PATH_NOT_EXIST);
		}

		File file = new File(path);
		if (!file.exists()) {
			WebUtil.getResponse().setHeader("iserror", "true");
			CallcenterAssert.createException(CallcenterError.NotFind, FILE_NOT_EXIST);
		}
		return FileUtil.download(file, WebUtil.getResponse(),coreFile.getName());
	}

	@Override
	public byte[] getByte(ResourceFile coreFile) {
		String path = coreFile.getPath();
		CallcenterAssert.notEmpty(path,CallcenterError.Parser,FILE_PATH_NOT_EXIST);

		File file = new File(path);
		CallcenterAssert.isTrue(file.exists(),CallcenterError.NotFind,FILE_NOT_EXIST);

		return cn.hutool.core.io.FileUtil.readBytes(file);
	}

	@Override
	public Boolean deleteFile(ResourceFile tbCoreFile) {
		File file = new File(tbCoreFile.getPath());
		FileUtil.deleteFile(file);
		return true;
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
		File file = new File(coreFile.getPath());
		return StringUtil.concat(domain, StringPool.SLASH, Optional.ofNullable(file.getParentFile()).map(File::getName).orElse(StringPool.EMPTY), StringPool.SLASH, file.getName());
	}
}
