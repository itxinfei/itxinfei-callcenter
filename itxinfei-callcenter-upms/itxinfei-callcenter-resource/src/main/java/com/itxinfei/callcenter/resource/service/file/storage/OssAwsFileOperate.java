package com.itxinfei.callcenter.resource.service.file.storage;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.io.FileTypeUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.itxinfei.callcenter.resource.dbs.dao.ResourceFileDao;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceFile;
import com.itxinfei.callcenter.resource.dbs.entity.ResourceOss;
import com.itxinfei.callcenter.resource.service.file.FileOperate;
import com.itxinfei.callcenter.resource.service.file.properties.FileProperties;
import lombok.Cleanup;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.*;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;

/**
 * AWS S3文件操作实现
 * <p>
 * 使用AWS S3作为存储服务的文件操作实现类
 * </p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class OssAwsFileOperate implements FileOperate {

    private final S3Client s3Client;
    private final S3Presigner presigner;
    private final ResourceOss resourceOss;
    private final ResourceFileDao fileDao;
    private final FileProperties fileProperties;

    public OssAwsFileOperate(ResourceOss resourceOss, ResourceFileDao fileDao, FileProperties fileProperties){
        // S3 兼容存储（RustFS / MinIO）必须走自建端点 + path-style；
        // 端点取后台配置的内网地址优先、回落外网地址，两者都空才按官方 AWS 处理
        String endpoint = Fc.isNotBlank(resourceOss.getInternalAddress())
                ? resourceOss.getInternalAddress()
                : resourceOss.getExternalAddress();
        // 自建存储的 region 只是签名占位，没填就按 us-east-1，避免 Region.of(null) 直接抛异常
        Region region = Region.of(Fc.isBlank(resourceOss.getRegion()) ? "us-east-1" : resourceOss.getRegion());
        AwsCredentialsProvider credentials = () -> new AwsCredentials() {
            @Override
            public String accessKeyId() {
                return resourceOss.getAccessKey();
            }

            @Override
            public String secretAccessKey() {
                return resourceOss.getSecretKey();
            }
        };

        S3ClientBuilder builder = S3Client.builder().credentialsProvider(credentials).region(region);
        S3Presigner.Builder presignBuilder = S3Presigner.builder().credentialsProvider(credentials).region(region);
        if (Fc.isNotBlank(endpoint)) {
            URI uri = URI.create(endpoint.trim());
            builder.endpointOverride(uri).forcePathStyle(Boolean.TRUE);
            presignBuilder.endpointOverride(uri)
                    .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(Boolean.TRUE).build());
        } else {
            builder.serviceConfiguration(cfg -> cfg.multiRegionEnabled(Boolean.TRUE));
        }
        s3Client = builder.build();
        presigner = presignBuilder.build();

        this.resourceOss = resourceOss;
        this.fileDao = fileDao;
        this.fileProperties = fileProperties;
    }

    @Override
    public ResourceFile upload(byte[] bytes, String name, Long size, Long groupId) {

        String type = FileTypeUtil.getType(IoUtil.toStream(bytes), name);
        // S3 的 key 必须用正斜杠；用 File.separator 会在 Windows 开发机上生成带反斜杠的 key
        String key = DateUtil.format(DateUtil.date(), DatePattern.PURE_DATE_PATTERN) + StringPool.SLASH + IdUtil.objectId() + StringPool.DOT + type;

        PutObjectResponse result = s3Client.putObject(builder -> builder
                .bucket(resourceOss.getBucketName())
                .key(key), RequestBody.fromBytes(bytes));

        log.info("AWS上传完成===>{}", JSON.toJSONString(result));

        ResourceFile coreFile = new ResourceFile();
        coreFile.setFileType(type);
        coreFile.setFileSize(size);
        coreFile.setId(Fc.randomSnowFlakeId());
        coreFile.setMark(DesUtil.encrypt(Fc.toStr(coreFile.getId()), fileProperties.getDesKey()));
        coreFile.setStorageType(resourceOss.getCode());
        coreFile.setPath(key);
        coreFile.setName(name);
		coreFile.setGroupId(groupId);

        if (!fileDao.save(coreFile)){
            s3Client.deleteObject(builder -> builder.key(key).bucket(resourceOss.getBucketName()));
        }

        return coreFile;
    }

    @Override
    public Boolean download(ResourceFile coreFile) throws IOException {

        @Cleanup ResponseInputStream<GetObjectResponse> responseInputStream = s3Client.getObject(builder -> builder
                .bucket(resourceOss.getBucketName())
                .key(coreFile.getPath()));
        // S3/MinIO 的 ResponseInputStream.available() 只反映当前缓冲块，必须用响应里的真实长度，否则音频/视频下载被截断
        long contentLength = responseInputStream.response().contentLength();
        return FileUtil.download(responseInputStream, contentLength, WebUtil.getResponse(), coreFile.getName());
    }

    @Override
    @SneakyThrows(IOException.class)
    public byte[] getByte(ResourceFile coreFile) {
        @Cleanup ResponseInputStream<GetObjectResponse> responseInputStream = s3Client.getObject(builder -> builder
                .bucket(resourceOss.getBucketName())
                .key(coreFile.getPath()));
        return IoUtil.readBytes(responseInputStream);
    }

    @Override
    public Boolean deleteFile(ResourceFile tbCoreFile) {
        s3Client.deleteObject(builder -> builder.key(tbCoreFile.getPath()).bucket(resourceOss.getBucketName()));
        return Boolean.TRUE;
    }

    @Override
    public String getUrl(ResourceFile coreFile) {
        // 私有 bucket 直接拼域名会 403，改用预签名地址；有效期 60 分钟，够前端播放与下载
        PresignedGetObjectRequest presigned = presigner.presignGetObject(builder -> builder
                .signatureDuration(Duration.ofMinutes(60))
                .getObjectRequest(GetObjectRequest.builder()
                        .bucket(resourceOss.getBucketName())
                        .key(coreFile.getPath())
                        .build()));
        return presigned.url().toString();
    }

}
