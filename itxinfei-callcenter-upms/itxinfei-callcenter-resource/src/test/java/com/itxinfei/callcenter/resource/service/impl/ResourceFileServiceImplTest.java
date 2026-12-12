package com.itxinfei.callcenter.resource.service.impl;

import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.resource.dbs.dao.ResourceFileDao;
import com.itxinfei.callcenter.resource.dbs.dao.ResourceFileGroupDao;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceFile;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceFileGroupDO;
import com.itxinfei.callcenter.resource.pojo.MoveBO;
import com.itxinfei.callcenter.resource.support.SpringUtilStub;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.common.constants.CacheNames.FILE_KEY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ResourceFileServiceImpl} 的写操作口径：
 * <ul>
 *   <li>更新文件时 content / storageType / path 是不可修改项，必须被抹掉再落库</li>
 *   <li>删除分组先把组内文件移出再删组，顺序不能反（否则文件挂到已删分组）</li>
 *   <li>detailFile 的字符串 id 转 Long 后查询</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ResourceFileServiceImplTest {

    @Mock
    private ResourceFileDao coreFileDao;
    @Mock
    private ResourceFileGroupDao fileGroupDao;

    private ResourceFileServiceImpl service;

    @BeforeAll
    static void installSpringUtil() {
        // CacheUtil 静态块依赖 Spring 容器，必须在任何 CacheUtil 引用前注入
        SpringUtilStub.install();
    }

    @BeforeEach
    void setUp() {
        service = new ResourceFileServiceImpl(coreFileDao, fileGroupDao);
    }

    @Test
    void updateById_nullsImmutableFieldsAndClearsCache() {
        ResourceFile file = new ResourceFile();
        file.setId(1L);
        file.setNote("新备注");
        file.setContent(new byte[]{1, 2, 3});
        file.setStorageType("aliyun");
        file.setPath("/a/b.txt");

        try (MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class)) {
            service.updateById(file);

            ArgumentCaptor<ResourceFile> captor = ArgumentCaptor.forClass(ResourceFile.class);
            verify(coreFileDao).updateById(captor.capture());
            ResourceFile saved = captor.getValue();
            assertNull(saved.getContent(), "内容不可通过更新接口改");
            assertNull(saved.getStorageType(), "存储类型不可通过更新接口改");
            assertNull(saved.getPath(), "路径不可通过更新接口改");
            assertEquals("新备注", saved.getNote(), "普通字段应保留");
            cache.verify(() -> CacheUtil.clear(FILE_KEY));
        }
    }

    @Test
    void deleteGroup_movesFilesOutBeforeDeleting() {
        when(fileGroupDao.removeById(9L)).thenReturn(true);

        service.deleteGroup(9L);

        // 先 moveUnGroup 再 removeById：反了会让文件指向已删分组
        InOrder order = inOrder(coreFileDao, fileGroupDao);
        order.verify(coreFileDao).moveUnGroup(9L);
        order.verify(fileGroupDao).removeById(9L);
    }

    @Test
    void detailFile_convertsStringToLong() {
        service.detailFile("123");

        verify(coreFileDao).detailFile(123L);
    }

    @Test
    void add_savesViaDao() {
        ResourceFile file = new ResourceFile();
        file.setId(3L);
        when(coreFileDao.save(file)).thenReturn(true);

        service.add(file);

        verify(coreFileDao).save(file);
    }

    @Test
    void listPage_and_getContent_delegate() {
        Map<String, Object> query = Map.of("groupId", 1L);
        service.listPage(query);
        verify(coreFileDao).listPage(query);

        service.getContentById(5L);
        verify(coreFileDao).getContentById(5L);
    }
}
