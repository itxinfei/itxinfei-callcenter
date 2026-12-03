package com.itxinfei.xfhj.resource.service.sms;

import com.itxinfei.xfhj.common.enums.SmsCategoryEnum;
import com.itxinfei.xfhj.resource.dbs.dao.ResourceSmsDao;
import com.itxinfei.xfhj.resource.dbs.entity.ResourceSms;
import com.itxinfei.xfhj.resource.service.sms.properties.AliSmsProperties;
import com.itxinfei.xfhj.resource.service.sms.storage.AliSmsTemplate;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;
import com.itxinfei.xfhj.platform.exception.JpowerError;
import com.itxinfei.xfhj.platform.exception.JpowerAssert;
import com.itxinfei.xfhj.platform.util.BeanUtil;
import com.itxinfei.xfhj.platform.util.Fc;
import com.itxinfei.xfhj.platform.util.GuavaCache;

import java.util.concurrent.TimeUnit;

import static com.itxinfei.xfhj.common.constants.ServiceCodeConstants.NOT_FOUND_SMS_TEMPLATE;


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
