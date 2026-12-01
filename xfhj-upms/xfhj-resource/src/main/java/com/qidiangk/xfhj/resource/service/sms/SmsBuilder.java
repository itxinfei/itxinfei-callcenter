package com.qidiangk.xfhj.resource.service.sms;

import com.qidiangk.xfhj.common.enums.SmsCategoryEnum;
import com.qidiangk.xfhj.resource.dbs.dao.ResourceSmsDao;
import com.qidiangk.xfhj.resource.dbs.entity.ResourceSms;
import com.qidiangk.xfhj.resource.service.sms.properties.AliSmsProperties;
import com.qidiangk.xfhj.resource.service.sms.storage.AliSmsTemplate;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;
import com.qidiangk.xfhj.platform.exception.JpowerError;
import com.qidiangk.xfhj.platform.exception.JpowerAssert;
import com.qidiangk.xfhj.platform.util.BeanUtil;
import com.qidiangk.xfhj.platform.util.Fc;
import com.qidiangk.xfhj.platform.util.GuavaCache;

import java.util.concurrent.TimeUnit;

import static com.qidiangk.xfhj.common.constants.ServiceCodeConstants.NOT_FOUND_SMS_TEMPLATE;


/**
 * 短信构建器
 *
 * @author mr.g
 */
@Component
@AllArgsConstructor
public class SmsBuilder {

    private final GuavaCache<SmsTemplate> cache = GuavaCache.getInstance(5L, TimeUnit.MINUTES);
    private ResourceSmsDao resourceSmsDao;

    /**
     * 获取短信模板
     *
     * @param code 短信编码
     * @return SmsTemplate 短信模板
     * @author mr.g
     * @since 2024-03-06
     */
    public SmsTemplate getTemplate(String code){
        SmsTemplate smsTemplate = cache.get(code);
        if (Fc.notNull(smsTemplate)){
            return smsTemplate;
        }

        ResourceSms resourceSms = resourceSmsDao.getByCode(code);
        switch (SmsCategoryEnum.getEnum(resourceSms.getCategory())) {
            case ALI:
                smsTemplate = new AliSmsTemplate(BeanUtil.copyProperties(resourceSms, AliSmsProperties.class));
                cache.put(code, smsTemplate);
                return smsTemplate;
            default:
                JpowerAssert.createException(JpowerError.NotFind, NOT_FOUND_SMS_TEMPLATE);
                return null;
        }
    }

}
