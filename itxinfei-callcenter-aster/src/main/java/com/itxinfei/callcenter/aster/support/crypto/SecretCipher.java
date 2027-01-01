package com.itxinfei.callcenter.aster.support.crypto;

import lombok.extern.slf4j.Slf4j;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 敏感字段（模型 api_key）落库加解密。AES-256/GCM，随机 IV 拼在密文前，统一前缀 {@code enc:v1:}。
 *
 * <p>密钥来源优先级：环境变量 {@code ITXINFEI_CALLCENTER_SECRET_KEY} → JVM 参数 {@code -Ditxinfei-callcenter.secret-key=...} → 内置开发密钥。
 * 前两者都缺失时用内置密钥保证单机可跑，但生产必须配置，否则换机器/重装后旧密文解不开。</p>
 *
 * <p>兼容存量明文：没有 {@code enc:v1:} 前缀的值按明文原样返回，下次编辑保存时自动转成密文。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public final class SecretCipher {

    private static final String PREFIX = "enc:v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    /** 仅用于本地开发兜底，生产必须通过 ITXINFEI_CALLCENTER_SECRET_KEY 覆盖 */
    private static final String DEV_KEY = "itxinfei-callcenter-dev-only-secret-key-do-not-use-in-prod";

    private static final SecretKeySpec KEY;
    private static final SecureRandom RANDOM = new SecureRandom();

    static {
        String secret = System.getenv("ITXINFEI_CALLCENTER_SECRET_KEY");
        if (secret == null || secret.isBlank()) {
            secret = System.getProperty("itxinfei-callcenter.secret-key");
        }
        if (secret == null || secret.isBlank()) {
            secret = DEV_KEY;
            log.warn("未配置 ITXINFEI_CALLCENTER_SECRET_KEY，模型 api_key 使用内置开发密钥加密，生产环境请务必配置");
        }
        KEY = new SecretKeySpec(sha256(secret), "AES");
    }

    private SecretCipher() {
    }

    /** 加密；空值原样返回，便于 null/空串直接落库 */
    public static String encrypt(String plain) {
        if (plain == null || plain.isBlank()) {
            return plain;
        }
        if (isEncrypted(plain)) {
            return plain;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, KEY, new GCMParameterSpec(TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[iv.length + cipherText.length];
            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(cipherText, 0, payload, iv.length, cipherText.length);
            return PREFIX + Base64.getEncoder().encodeToString(payload);
        } catch (Exception e) {
            // 加密失败不能把明文落库，直接抛出由上层事务回滚
            throw new IllegalStateException("模型 api_key 加密失败", e);
        }
    }

    /** 解密；不是密文格式（存量明文）原样返回 */
    public static String decrypt(String stored) {
        if (stored == null || stored.isBlank() || !isEncrypted(stored)) {
            return stored;
        }
        try {
            byte[] payload = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
            byte[] iv = new byte[IV_LENGTH];
            System.arraycopy(payload, 0, iv, 0, IV_LENGTH);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, KEY, new GCMParameterSpec(TAG_BITS, iv));
            byte[] plain = cipher.doFinal(payload, IV_LENGTH, payload.length - IV_LENGTH);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            // 密钥变更或密文损坏时返回空串，避免把密文当 Key 发给模型侧
            log.error("模型 api_key 解密失败，请检查 ITXINFEI_CALLCENTER_SECRET_KEY 是否与加密时一致", e);
            return "";
        }
    }

    public static boolean isEncrypted(String value) {
        return value != null && value.startsWith(PREFIX);
    }

    /** 回显用掩码：保留头 3 位与尾 4 位，短 Key 全部打码 */
    public static String mask(String plain) {
        if (plain == null || plain.isBlank()) {
            return "";
        }
        String value = decrypt(plain);
        if (value == null || value.isBlank()) {
            return "****";
        }
        if (value.length() <= 8) {
            return "****";
        }
        return value.substring(0, 3) + "****" + value.substring(value.length() - 4);
    }

    private static byte[] sha256(String secret) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("初始化 api_key 加密密钥失败", e);
        }
    }
}
