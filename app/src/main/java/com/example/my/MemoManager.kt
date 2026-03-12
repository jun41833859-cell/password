package com.example.my

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 备忘录管理类，提供加密存储功能
 */
object MemoManager {
    private const val KEY_ALIAS = "MemoKeyV1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val MEMO_FILE_NAME = "app_memo_secure.txt"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_SIZE = 12
    private const val TAG_SIZE = 128

    /**
     * 获取或创建加密密钥
     */
    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        
        // 尝试获取现有密钥
        val existingKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existingKey != null) return existingKey

        // 创建新密钥
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    /**
     * 加密并保存备忘录
     */
    fun saveMemo(context: Context, text: String): Boolean {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            
            val iv = cipher.iv // GCM 自动生成的 IV
            val encryptedBytes = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
            
            // 存储结构：IV (12 bytes) + Encrypted Data
            val combined = ByteArray(iv.size + encryptedBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encryptedBytes, 0, combined, iv.size, encryptedBytes.size)
            
            val base64Encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
            val file = File(context.filesDir, MEMO_FILE_NAME)
            file.writeText(base64Encoded)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * 读取并解密备忘录
     */
    fun loadMemo(context: Context): String {
        return try {
            val file = File(context.filesDir, MEMO_FILE_NAME)
            if (!file.exists()) return ""
            
            val base64Encoded = file.readText()
            val combined = Base64.decode(base64Encoded, Base64.NO_WRAP)
            
            if (combined.size <= IV_SIZE) return ""
            
            // 提取 IV 和加密数据
            val iv = ByteArray(IV_SIZE)
            val encryptedBytes = ByteArray(combined.size - IV_SIZE)
            System.arraycopy(combined, 0, iv, 0, IV_SIZE)
            System.arraycopy(combined, IV_SIZE, encryptedBytes, 0, encryptedBytes.size)
            
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(TAG_SIZE, iv)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), spec)
            
            val decryptedBytes = cipher.doFinal(encryptedBytes)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }
}
