package com.petcare.common;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

// 旧账号首次登录成功后才迁移密码，摘要须能写入原有的 VARCHAR(100)。
public final class Passwords {
    private Passwords() {}
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String PREFIX = "pbkdf2-v1:";
    public static boolean legacy(String saved) {
        return !saved.startsWith(PREFIX);
    }
    private static byte[] derive(String value, byte[] salt) {
        var spec = new PBEKeySpec(value.toCharArray(), salt, 600000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        } finally {
            spec.clearPassword();
        }
    }
    public static String encode(String value) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        var encoder = Base64.getEncoder();
        return PREFIX + encoder.encodeToString(salt) + ":" + encoder.encodeToString(derive(value, salt));
    }
    public static boolean matches(String value, String saved) {
        if (legacy(saved)) return saved.equals(value);
        String[] parts = saved.split(":");
        if (parts.length != 3) return false;
        var decoder = Base64.getDecoder();
        return MessageDigest.isEqual(derive(value, decoder.decode(parts[1])), decoder.decode(parts[2]));
    }
}
