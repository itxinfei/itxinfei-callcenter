package com.itxinfei.callcenter.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 下拉选择项
 *
 * @author itxinfei
 */
@Data
public class SelectVO implements Serializable {

	@Schema(description = "CODE")
	private String code;
	@Schema(description = "名称")
	private String name;

}
