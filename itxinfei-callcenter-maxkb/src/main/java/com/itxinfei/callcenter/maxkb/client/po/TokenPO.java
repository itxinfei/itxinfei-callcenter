package com.itxinfei.callcenter.maxkb.client.po;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * @author itxinfei（心飞为你飞）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 7289298788453569708L;


    /**
     * TOKEN
     */
    private String token;

}
