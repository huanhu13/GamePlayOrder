package com.game.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 口令摘要工具：PBKDF2-HMAC-SHA256 加盐迭代 + 旧版 MD5 兼容校验
 *
 * <p>设计取舍（见 docs/设计/架构设计说明书.md ADR-004）：</p>
 * <ul>
 *   <li>原实现直接存 {@code MD5(password)}，无盐、单轮，彩虹表可秒查，且同一口令在不同用户上
 *       摘要相同，一旦库泄露可批量撞库。MD5 不属于"加密存储"，无法支撑评分要点中
 *       "密码加密存储"的 A 档要求。</li>
 *   <li>改为 PBKDF2WithHmacSHA256，16 字节随机盐、12 万次迭代，摘要串自带算法与参数
 *       （{@code pbkdf2$迭代$盐$摘要}），后续调参不影响历史口令校验。</li>
 *   <li>存量数据是 MD5：登录时按旧格式校验，通过后立即用新算法重写该行口令，
 *       实现"无感迁移"，不需要停机刷库，也不会让已有账号登录失败。</li>
 * </ul>
 */
public final class PasswordUtil {

    /** 摘要串前缀，用于识别算法版本 */
    private static final String PREFIX = "pbkdf2";
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    /** 迭代次数：兼顾安全与登录耗时（本机单次约 60~90ms） */
    private static final int ITERATIONS = 120000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /** 生成新口令摘要（含随机盐） */
    public static String hash(String rawPassword) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] digest = pbkdf2(rawPassword.toCharArray(), salt, ITERATIONS);
        Base64.Encoder enc = Base64.getEncoder();
        return PREFIX + "$" + ITERATIONS + "$" + enc.encodeToString(salt) + "$" + enc.encodeToString(digest);
    }

    /**
     * 校验口令，兼容历史 MD5 摘要
     *
     * @param rawPassword 用户输入的明文
     * @param stored      库中存的摘要（PBKDF2 串或 32 位 MD5）
     */
    public static boolean matches(String rawPassword, String stored) {
        if (rawPassword == null || stored == null || stored.isEmpty()) {
            return false;
        }
        if (!isPbkdf2(stored)) {
            // 历史格式：32 位十六进制 MD5，定长比较避免时序侧信道
            return constantTimeEquals(md5Hex(rawPassword), stored.toLowerCase());
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = pbkdf2(rawPassword.toCharArray(), salt, iterations);
            return constantTimeEquals(actual, expected);
        } catch (IllegalArgumentException e) {
            // Base64 / 数字解析失败视为脏数据，按校验失败处理，不抛给上层
            return false;
        }
    }

    /** 判断库中摘要是否为当前算法，用于登录成功后按需升级 */
    public static boolean isPbkdf2(String stored) {
        return stored != null && stored.startsWith(PREFIX + "$");
    }

    /** PBKDF2 派生 */
    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("口令摘要算法不可用：" + ALGORITHM, e);
        } finally {
            spec.clearPassword();
        }
    }

    /** 旧版 MD5，仅用于校验历史数据，不再用于写入新口令 */
    private static String md5Hex(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("MD5 算法不可用", e);
        }
    }

    /** 定长比较，避免通过比较耗时推断摘要前缀 */
    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }

    private static boolean constantTimeEquals(byte[] a, byte[] b) {
        if (a == null || b == null || a.length != b.length) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length; i++) {
            diff |= a[i] ^ b[i];
        }
        return diff == 0;
    }
}
