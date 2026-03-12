package com.example.my

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * 用户数据管理类，用于存储和管理用户信息
 */
object UserManager {
    private const val PREFS_NAME = "UserPrefs"
    private const val KEY_AVATAR_PATH = "avatar_path"
    private const val AVATAR_FILE_NAME = "user_avatar.jpg"
    
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var avatarFile: File
    
    /**
     * 初始化UserManager
     */
    fun init(context: Context) {
        sharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        avatarFile = File(context.filesDir, AVATAR_FILE_NAME)
    }
    
    /**
     * 获取头像文件路径
     */
    fun getAvatarPath(): String? {
        return sharedPreferences.getString(KEY_AVATAR_PATH, null)
    }
    
    /**
     * 保存头像到本地存储
     */
    fun saveAvatar(bitmap: Bitmap): Boolean {
        return try {
            val outputStream = FileOutputStream(avatarFile)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            outputStream.close()
            
            // 保存头像路径到SharedPreferences
            with(sharedPreferences.edit()) {
                putString(KEY_AVATAR_PATH, avatarFile.absolutePath)
                apply()
            }
            true
        } catch (e: IOException) {
            e.printStackTrace()
            false
        }
    }
    
    /**
     * 加载头像
     */
    fun loadAvatar(): Bitmap? {
        val avatarPath = getAvatarPath()
        return if (avatarPath != null && File(avatarPath).exists()) {
            BitmapFactory.decodeFile(avatarPath)
        } else {
            null
        }
    }
    
    /**
     * 删除头像
     */
    fun deleteAvatar(): Boolean {
        val avatarPath = getAvatarPath()
        return if (avatarPath != null) {
            val file = File(avatarPath)
            val deleted = file.delete()
            if (deleted) {
                with(sharedPreferences.edit()) {
                    remove(KEY_AVATAR_PATH)
                    apply()
                }
            }
            deleted
        } else {
            false
        }
    }
}
