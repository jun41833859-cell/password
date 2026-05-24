package com.example.my

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.my.databinding.FragmentPasswordGeneratorBinding
import java.security.MessageDigest

class PasswordGeneratorFragment : Fragment() {

    private var _binding: FragmentPasswordGeneratorBinding? = null
    private val binding get() = _binding!!
    
    // 秘密管理器入口逻辑
    private var backdoorStep = 0

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPasswordGeneratorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
        binding.inputChars.requestFocus()
    }

    private fun setupListeners() {
        binding.generateButton.setOnClickListener { 
            generatePassword()
            if (backdoorStep == 1 || backdoorStep == 2) {
                backdoorStep++
                if (backdoorStep == 3) {
                    openSecretManager()
                    backdoorStep = 0
                }
            } else {
                backdoorStep = 0
            }
        }
        
        binding.clearButton.setOnClickListener { 
            clearInput() 
            backdoorStep = 1
        }
        
        binding.copyButton.setOnClickListener { copyPassword() }
        
        binding.symbolSwitch.setOnCheckedChangeListener { _, _ ->
            if (binding.inputChars.text.length == 3) {
                generatePassword()
            }
        }
    }

    private fun openSecretManager() {
        parentFragmentManager.beginTransaction()
            .replace(android.R.id.content, SecretManagerFragment())
            .addToBackStack(null)
            .commit()
    }

    private fun generatePassword() {
        val inputValue = binding.inputChars.text.toString()
        
        // 验证条件：必须是3位，且只能是数字或英文字母
        val regex = Regex("^[a-zA-Z0-9]{3}$")
        if (!inputValue.matches(regex)) {
            showMessage("输入不符合条件", isError = true)
            binding.passwordOutput.text = ""
            binding.copyButton.isEnabled = false
            return
        }
        hideMessage()

        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.inputChars.windowToken, 0)

        try {
            val hash = PasswordGenerator.sha256(inputValue)
            val includeSymbols = binding.symbolSwitch.isChecked
            val password = PasswordGenerator.generateFromHash(hash, includeSymbols)
            binding.passwordOutput.text = password
            binding.copyButton.isEnabled = true
            
            binding.root.postDelayed({
                copyPassword(autoCopy = true)
            }, 100)
        } catch (e: Exception) {
            e.printStackTrace()
            showMessage("生成失败", isError = true)
            binding.passwordOutput.text = ""
            binding.copyButton.isEnabled = false
        }
    }

    private fun clearInput() {
        binding.inputChars.text.clear()
        binding.passwordOutput.text = ""
        binding.copyButton.isEnabled = false
        hideMessage()
        binding.inputChars.requestFocus()
    }

    private fun copyPassword(autoCopy: Boolean = false) {
        val passwordToCopy = binding.passwordOutput.text.toString()
        if (passwordToCopy.isEmpty()) return

        try {
            val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: throw Exception("无法获取剪贴板服务")

            val clip = ClipData.newPlainText("password", passwordToCopy)
            clipboard.setPrimaryClip(clip)
            
            showMessage(if (autoCopy) "密码已自动复制" else "密码已复制: $passwordToCopy", isError = false)
        } catch (e: Exception) {
            e.printStackTrace()
            showMessage("复制失败", isError = true)
        }
    }

    private fun showMessage(message: String, isError: Boolean) {
        binding.messageTextView.visibility = View.VISIBLE
        binding.messageTextView.text = message
        if (isError) {
            binding.messageTextView.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.error_background))
            binding.messageTextView.setTextColor(ContextCompat.getColor(requireContext(), R.color.error_text))
        } else {
            binding.messageTextView.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.success_background))
            binding.messageTextView.setTextColor(ContextCompat.getColor(requireContext(), R.color.success_text))
        }
    }

    private fun hideMessage() {
        binding.messageTextView.visibility = View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

object PasswordGenerator {
    private const val CHARSET_LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private const val CHARSET_DIGITS = "0123456789"
    private const val CHARSET_SYMBOLS = "?!:<>=&,._-/+*"

    fun sha256(input: String): String {
        val bytes = input.toByteArray()
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)
        return digest.fold("") { str, it -> str + "%02x".format(it) }
    }

    fun generateFromHash(hash: String, includeSymbols: Boolean): String {
        val excludeSymbols = !includeSymbols
        val charCounts = if (excludeSymbols) {
            listOf(Pair(CHARSET_LETTERS, 8), Pair(CHARSET_DIGITS, 2))
        } else {
            listOf(Pair(CHARSET_LETTERS, 4), Pair(CHARSET_DIGITS, 4), Pair(CHARSET_SYMBOLS, 2))
        }
        val password = mutableListOf<Char>()
        var hashIndex = 0
        for ((pool, count) in charCounts) {
            for (i in 0 until count) {
                val hex = hash.substring(hashIndex, (hashIndex + 2).coerceAtMost(hash.length))
                val value = hex.toInt(16)
                val index = value % pool.length
                password.add(pool[index])
                hashIndex = (hashIndex + 2) % hash.length
            }
        }
        hashIndex = 0
        for (i in password.size - 1 downTo 1) {
            val hex = hash.substring(hashIndex, (hashIndex + 2).coerceAtMost(hash.length))
            val value = hex.toInt(16)
            val j = value % (i + 1)
            val temp = password[i]
            password[i] = password[j]
            password[j] = temp
            hashIndex = (hashIndex + 2) % hash.length
        }
        return password.joinToString("")
    }
}
