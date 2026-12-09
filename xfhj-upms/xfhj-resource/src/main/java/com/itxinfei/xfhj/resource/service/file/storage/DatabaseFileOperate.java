package com.itxinfei.xfhj.resource.service.file.storage;

import cn.hutool.core.io.FileTypeUtil;
import cn.hutool.core.io.IoUtil;
import com.itxinfei.xfhj.common.constants.DefaultValConstants;
import com.itxinfei.xfhj.common.enums.OssCategoryEnum;
import com.itxinfei.xfhj.resource.dbs.dao.ResourceFileDao;
import com.itxinfei.xfhj.resource.dbs.entity.ResourceFile;
import com.itxinfei.xfhj.resource.service.file.FileOperate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.itxinfei.xfhj.platform.util.*;

import java.io.IOException;

/**
 * 数据库文件操作实现
 * <p>
 * 将文件内容直接存储到数据库中的实现类
 * </p>
 *
 * @author mr.g
 * @since 2020-07-28
 */
@Component(DatabaseFileOperate.STORAGE_TYPE)
@RequiredArgsConstructor
public class DatabaseFileOperate implements FileOperate {

	public static final String STORAGE_TYPE = "DATABASE";
	private final ResourceFileDao coreFileDao;

	@Override
	public ResourceFile upload(byte[] bytes, String name, Long size, Long groupId) {

		ResourceFile coreFile = new ResourceFile();
		coreFile.setFileType(FileTypeUtil.getType(IoUtil.toStream(bytes),name));
		coreFile.setFileSize(size);
		coreFile.setId(Fc.randomSnowFlakeId());
		coreFile.setMark(DesUtil.encrypt(Fc.toStr(coreFile.getId()), DefaultValConstants.FILE_DES_KEY));
		coreFile.setStorageType(OssCategoryEnum.DATABASE.name());
		coreFile.setContent(bytes);
		coreFile.setName(name);
		coreFile.setGroupId(groupId);

        coreFileDao.save(coreFile);

		return coreFile;
	}

	@Override
	public Boolean download(ResourceFile coreFile) throws IOException {
		return FileUtil.download(coreFile.getContent(), WebUtil.getResponse(), coreFile.getName());
	}

	@Override
	public byte[] getByte(ResourceFile coreFile) {
		return coreFileDao.getContentById(coreFile.getId());
	}

	/**
	 * 数据库型存储没有独立物理文件，删除动作由调用方移除库记录完成，这里直接成功。
	 */
	@Override
	public Boolean deleteFile(ResourceFile tbCoreFile) {
		return true;
	}

	/**
	 * 获取文件外链
	 *
	 * @param coreFile 文件实体
	 * @return String 文件外链地址
	 * @author mr.g
	 * @since 2020-07-28
	 */
	@Override
	public String getUrl(ResourceFile coreFile) {
		String url = WebUtil.getRequest().getRequestURL().toString();
		return StringUtil.replace(url, "/url/", "/download/");
	}
}
