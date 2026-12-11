package com.anfu.crm.module.wecom.service;

import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;

/**
 * 企业微信通讯录回调的签名校验与消息解密。
 */
@Component
public class WeComCrypto {

    private static final Charset UTF8 = StandardCharsets.UTF_8;

    public boolean verify(String token, String signature, String timestamp, String nonce, String encrypt) {
        if (token == null || token.isBlank() || signature == null) {
            return false;
        }
        String[] parts = {token, timestamp, nonce, encrypt};
        Arrays.sort(parts);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(String.join("", parts).getBytes(UTF8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                hex.append(String.format("%02x", value));
            }
            return hex.toString().equalsIgnoreCase(signature);
        } catch (NoSuchAlgorithmException ex) {
            return false;
        }
    }

    public String decrypt(String encodingAesKey, String encrypted, String receiveId) {
        try {
            byte[] key = Base64.getDecoder().decode(encodingAesKey + "=");
            byte[] iv = Arrays.copyOfRange(key, 0, 16);
            Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
            byte[] plain = cipher.doFinal(Base64.getDecoder().decode(encrypted));
            int pad = plain[plain.length - 1] & 0xFF;
            int contentLength = plain.length - pad;
            int messageLength = ByteBuffer.wrap(plain, 16, 4).getInt();
            String message = new String(plain, 20, messageLength, UTF8);
            int receiveLength = contentLength - 20 - messageLength;
            String receive = receiveLength > 0 ? new String(plain, 20 + messageLength, receiveLength, UTF8) : "";
            if (receiveId != null && !receiveId.isBlank() && !receiveId.equals(receive)) {
                throw new IllegalArgumentException("企业微信回调来源校验失败");
            }
            return message;
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("企业微信回调消息解密失败", ex);
        }
    }
}
