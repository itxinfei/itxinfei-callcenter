package com.itxinfei.callcenter.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * @author mr.g
 */
@Data
public class ResetUserVO implements Serializable {

	@Schema(description = "用户昵称")
	private String nickName;

}
