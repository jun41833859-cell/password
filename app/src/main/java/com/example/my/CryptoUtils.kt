package com.example.my

import android.util.Base64
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object CryptoUtils {
    private const val ALGORITHM = "AES/CBC/PKCS5Padding"
    // 使用固定的盐值增加安全性
    private const val SALT = "MySecretAppSalt"
    // 软件自动生成的内部固定密码，防止用户遗忘
    const val INTERNAL_KEY = "My_App_Internal_Backup_Key_2024"

    /**
     * 生成 AES 密钥
     */
    private fun generateKey(password: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = (password + SALT).toByteArray()
        val keyBytes = digest.digest(bytes)
        return SecretKeySpec(keyBytes, "AES")
    }

    /**
     * 加密字符串
     */
    fun encrypt(data: String, password: String): String {
        val key = generateKey(password)
        val cipher = Cipher.getInstance(ALGORITHM)
        // 使用固定 IV 简化，实际生产建议随机 IV 并存储
        val iv = IvParameterSpec(ByteArray(16)) 
        cipher.init(Cipher.ENCRYPT_MODE, key, iv)
        val encryptedBytes = cipher.doFinal(data.toByteArray())
        return Base64.encodeToString(encryptedBytes, Base64.DEFAULT)
    }

    /**
     * 解密字符串
     */
    fun decrypt(encryptedData: String, password: String): String {
        val key = generateKey(password)
        val cipher = Cipher.getInstance(ALGORITHM)
        val iv = IvParameterSpec(ByteArray(16))
        cipher.init(Cipher.DECRYPT_MODE, key, iv)
        val decodedBytes = Base64.decode(encryptedData, Base64.DEFAULT)
        val decryptedBytes = cipher.doFinal(decodedBytes)
        return String(decryptedBytes)
    }
}
