package com.example.my

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.example.my.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 初始化UserManager
        UserManager.init(this)

        setupListeners()
        
        // 自动触发生物识别
        performBiometricLogin()
    }

    private fun setupListeners() {
        // 生物识别登录按钮点击事件
        binding.biometricLoginButton.setOnClickListener {
            performBiometricLogin()
        }
    }
    
    // 执行生物识别登录
    private fun performBiometricLogin() {
        try {
            // 检查生物识别是否可用
            val biometricManager = BiometricManager.from(this)
            when (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)) {
                BiometricManager.BIOMETRIC_SUCCESS -> {
                    // 可以使用，继续
                }
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
                    Toast.makeText(this, "该设备不支持生物识别", Toast.LENGTH_LONG).show()
                    // 如果不支持，可以考虑降级方案或直接允许进入（根据安全性需求）
                    // 这里为了演示，我们依然允许进入
                    proceedToMain()
                    return
                }
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
                    Toast.makeText(this, "生物识别硬件不可用", Toast.LENGTH_SHORT).show()
                    return
                }
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                    Toast.makeText(this, "未设置生物识别，请在系统设置中添加", Toast.LENGTH_LONG).show()
                    return
                }
            }

            // 创建BiometricPrompt实例
            val executor = ContextCompat.getMainExecutor(this)
            val biometricPrompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    proceedToMain()
                }
                
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    // 用户取消或其他错误
                    Toast.makeText(this@LoginActivity, "验证错误: $errString", Toast.LENGTH_SHORT).show()
                }
                
                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    Toast.makeText(this@LoginActivity, "验证失败，请重试", Toast.LENGTH_SHORT).show()
                }
            })
            
            // 配置生物识别提示信息
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("安全访问")
                .setSubtitle("请进行身份验证以进入应用")
                .setNegativeButtonText("退出应用")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build()
                
            // 执行生物识别认证
            biometricPrompt.authenticate(promptInfo)
        } catch (e: Exception) {
            Toast.makeText(this, "生物识别启动失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun proceedToMain() {
        val intent = Intent(this, MainActivity::class.java)
        startActivity(intent)
        finish()
    }
}