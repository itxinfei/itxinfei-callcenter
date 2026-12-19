package com.itxinfei.callcenter.maxkb.service;

/**
 * 聊天Service
 *
 * @author itxinfei
 */
public interface IChatService {

    String chat(String phone, String id, String issue, Boolean reChat);

}
