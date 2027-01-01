package com.itxinfei.callcenter.system.api.cache.dict;

import cn.hutool.core.text.StrPool;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.common.enums.YYZLEnum;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.SpringUtil;
import com.itxinfei.callcenter.platform.util.WebUtil;
import com.itxinfei.callcenter.system.api.dto.SelectDTO;
import com.itxinfei.callcenter.system.api.feign.DictClient;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.I18N_KEY;

/**
 * 字典缓存
 *
 * @author itxinfei（心飞为你飞）
 **/
public class DictCache {

    private static final DictClient DICT_CLIENT;

    static {
        DICT_CLIENT = SpringUtil.getBean(DictClient.class);
    }

    /**
     * 通过字典类型和编码直接返回值
     *
     * @author itxinfei（心飞为你飞）
     * @param dictTypeCode 字典类型CODE
     * @param code CODE
     * @return 字典值
     **/
    public static String getDictByTypeAndCode(String dictTypeCode, String code) {
        List<SelectDTO> list = getDictByType(dictTypeCode);
        list = Fc.isNull(list)?new ArrayList<>():list;
        return list.stream()
                .filter(map -> Fc.equalsValue(map.getCode(),code))
                .map(SelectDTO::getName)
                .collect(Collectors.joining(StringPool.SPILT));
    }

    /**
     * 通过字典类型查询字典列表
     *
     * @author itxinfei（心飞为你飞）
     * @param dictTypeCode 字典类型CODE
     * @return 字典列表
     **/
    public static List<SelectDTO> getDictByType(String dictTypeCode) {
		String requestLocale = Fc.toStr(WebUtil.getHeader(I18N_KEY), YYZLEnum.CHINA.getValue());
        return CacheUtil.get(CacheNames.DICT_KEY, CacheNames.DICT_TYPE_KEY, requestLocale + StrPool.COLON + dictTypeCode,() -> {
            R<List<SelectDTO>> r = DICT_CLIENT.queryDictByType(dictTypeCode);
            return r.getData();
        });
    }
}
