package com.itxinfei.callcenter.resource.controller.api;

import com.itxinfei.callcenter.resource.api.dto.FileDTO;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceFile;
import com.itxinfei.callcenter.resource.service.ResourceFileService;
import com.itxinfei.callcenter.resource.service.file.FileOperateBuilder;
import com.itxinfei.callcenter.resource.service.file.FileUploadChecker;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.BeanUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.FileUtil;

import java.io.File;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

/**
 * 文件API客户端控制器
 * <p>
 * 提供文件相关的API接口实现
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Hidden
@RestController
@RequestMapping("/feign/resource/file")
@RequiredArgsConstructor
public class FileClientController implements FileClient {

    private final FileOperateBuilder operateBuilder;
    private final FileUploadChecker uploadChecker;
    private final ResourceFileService coreFileService;

    @Override
    @PostMapping(value = "/uploadFileByStorage",consumes = MediaType.MULTIPART_FORM_DATA_VALUE,produces =  MediaType.APPLICATION_PROBLEM_JSON_VALUE)
    public R<Long> uploadFile(@RequestParam("file") File file,@RequestParam("storageType") String storageType){
        uploadChecker.check(file.getName(), file.length(), null);
        ResourceFile coreFile = operateBuilder
                .getBuilder(storageType)
                .upload(FileUtil.readBytes(file), file.getName(), file.length(), null);
        return R.data(coreFile.getId());
    }

    @Override
    @PostMapping(value = "/uploadFile",consumes = MediaType.MULTIPART_FORM_DATA_VALUE,produces =  MediaType.APPLICATION_PROBLEM_JSON_VALUE)
    public R<Long> uploadFile(@RequestParam("file") File file){
        uploadChecker.check(file.getName(), file.length(), null);
        ResourceFile coreFile = operateBuilder
                .getBuilder(null)
                .upload(FileUtil.readBytes(file), file.getName(), file.length(), null);
        return R.data(coreFile.getId());
    }

    @Override
    @PostMapping(value = "/uploadByte",consumes = MediaType.MULTIPART_FORM_DATA_VALUE,produces =  MediaType.APPLICATION_PROBLEM_JSON_VALUE)
    public R<Long> uploadByte(@RequestParam("file") byte[] file, @RequestParam("fileName") String fileName){
        uploadChecker.check(fileName, file.length, null);
        ResourceFile coreFile = operateBuilder
                .getBuilder(null)
                .upload(file, fileName , Fc.toLong(file.length), null);
        return R.data(coreFile.getId());
    }

    @Override
    @GetMapping(value = "/fileUrl",produces=APPLICATION_JSON_VALUE)
    public R<String> fileUrl(@RequestParam Long id){

        ResourceFile coreFile = coreFileService.getById(id);
        return R.data(operateBuilder
                .getBuilder(coreFile.getStorageType())
                .getUrl(coreFile));
    }

    @Override
    @GetMapping(value = "/getFileDetail",produces=APPLICATION_JSON_VALUE)
    public R<FileDTO> getFileDetail(@RequestParam Long id) {
        ResourceFile coreFile = coreFileService.getById(id);
		FileDTO fileDTO = BeanUtil.copyProperties(coreFile, FileDTO.class);
		fileDTO.setContent(operateBuilder.getBuilder(coreFile.getStorageType()).getByte(coreFile));
        return R.data(fileDTO);
    }
}
