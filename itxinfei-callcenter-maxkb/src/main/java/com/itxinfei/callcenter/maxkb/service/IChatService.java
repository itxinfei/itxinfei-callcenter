package com.itxinfei.callcenter.maxkb.service;

/**
 * 聊天Service
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IChatService {

    String chat(String phone, String id, String issue, Boolean reChat);

}
