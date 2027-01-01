package com.itxinfei.callcenter.resource.api.feign;

import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.resource.api.dto.FileDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import com.itxinfei.callcenter.platform.rsp.R;

import java.io.File;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

/**
 * 文件客户端
 * 
 * @author itxinfei（心飞为你飞）
 **/
@FeignClient(value = AppConstant.ITXINFEI_CALLCENTER_RESOURCE, fallbackFactory = FileClientFallback.class, path = "/feign/resource/file")
public interface FileClient {

    /**
     * 保存文件
     * @author itxinfei（心飞为你飞）
     * @param file
     * @return R
     **/
    @PostMapping(value = "/uploadFileByStorage",consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces =  MediaType.APPLICATION_PROBLEM_JSON_VALUE)
    R<Long> uploadFile(@RequestPart("file") File file,@RequestParam("storageType") String storageType);

    /**
     * 保存文件
     * @author itxinfei（心飞为你飞）
     * @param file
     * @return R
     **/
    @PostMapping(value = "/uploadFile",consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces =  MediaType.APPLICATION_PROBLEM_JSON_VALUE)
    R<Long> uploadFile(@RequestPart("file") File file);

    /**
     * 保存文件
     * @author itxinfei（心飞为你飞）
     * @param file 文件流
     * @param fileName 文件名
     * @return R
     **/
    @PostMapping(value = "/uploadByte",consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_PROBLEM_JSON_VALUE)
    R<Long> uploadByte(@RequestPart("file") byte[] file, @RequestParam("fileName") String fileName);

    /**
     * 获取文件外链
     * @author itxinfei（心飞为你飞）
     * @param id
     * @return
     **/
    @GetMapping(value = "/fileUrl",produces=APPLICATION_JSON_VALUE)
    R<String> fileUrl(@RequestParam("base") Long id);

    /**
     * 获取文件内容
     * @author itxinfei（心飞为你飞）
     * @param id
     * @return R
     **/
    @GetMapping(value = "/getFileDetail",produces=APPLICATION_JSON_VALUE)
    R<FileDTO> getFileDetail(@RequestParam("base") Long id);
}