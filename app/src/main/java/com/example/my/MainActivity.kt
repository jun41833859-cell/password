package com.example.my

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import com.example.my.databinding.ActivityMainBinding // 导入View Binding类
import android.view.inputmethod.InputMethodManager
import android.os.Handler
import android.os.Looper
import java.security.MessageDigest

const val REQ_GALLERY = 1001
const val REQ_CAMERA = 1002
const val PERM_CAMERA = 1003

class MainActivity : AppCompatActivity() {

    // 修改：使用 View Binding，不再需要单独声明每个视图
    private lateinit var binding: ActivityMainBinding
    
    // 主线程Handler，用于延迟执行剪贴板操作
    private val mainHandler = Handler(Looper.getMainLooper())

    // 只保留密码生成器相关变量

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 初始化 View Binding
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 初始化UserManager
        UserManager.init(this)

        setupListeners()
        loadUserAvatar()
        binding.inputChars.requestFocus()
    }



    private fun setupListeners() {
        binding.inputChars.filters = arrayOf(
            InputFilter.LengthFilter(3),
            InputFilter { source, _, _, _, _, _ ->
                source.filter { it.isLetterOrDigit() }
            }
        )

        // 使用 KTX 简化文本监听
        binding.inputChars.doAfterTextChanged { s ->
            if (s?.length == 3) {
                generatePassword()
            }
        }

        binding.generateButton.setOnClickListener { generatePassword() }
        binding.clearButton.setOnClickListener { clearInput() }
        binding.copyButton.setOnClickListener { copyPassword() }
        binding.userAvatarImageView.setOnClickListener { showUserMenu(it) }
        binding.memoButton.setOnClickListener { showMemoDialog() }
        
        // 当开关状态改变时重新生成
        binding.symbolSwitch.setOnCheckedChangeListener { _, _ ->
            if (binding.inputChars.text.length == 3) {
                generatePassword()
            }
        }
    }

    private fun showMemoDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_memo, null)
        val memoEditText = dialogView.findViewById<EditText>(R.id.memoEditText)
        val editBtn = dialogView.findViewById<View>(R.id.editModeBtn)
        val saveBtn = dialogView.findViewById<View>(R.id.saveModeBtn)
        val closeBtn = dialogView.findViewById<View>(R.id.closeDialogButton)
        
        // 加载现有备忘录
        val existingMemo = MemoManager.loadMemo(this)
        memoEditText.setText(existingMemo)
        
        // 添加弹性滚动效果
        setupElasticScrolling(memoEditText)
        
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        // 设置透明背景以支持圆角
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        
        // 设置软键盘模式为调整大小，确保键盘弹出时文本可见
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        
        dialog.show()
        
        // 设置对话框全屏显示（从顶部到底部）
        dialog.window?.setLayout(
            android.view.WindowManager.LayoutParams.MATCH_PARENT,
            android.view.WindowManager.LayoutParams.MATCH_PARENT
        )

        // 进入编辑模式
        fun enterEditMode() {
            memoEditText.apply {
                isFocusable = true
                isFocusableInTouchMode = true
                isClickable = true
                isCursorVisible = true
                setBackgroundResource(R.drawable.edittext_background)
                requestFocus()
                setSelection(text.length)
            }
            
            editBtn.visibility = View.GONE
            saveBtn.visibility = View.VISIBLE
            
            // 延迟显示键盘以确保布局已调整
            memoEditText.postDelayed({
                val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                imm.showSoftInput(memoEditText, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            }, 100)
        }

        // 退出编辑模式
        fun exitEditMode(save: Boolean = true) {
            if (save) {
                val newMemo = memoEditText.text.toString()
                if (MemoManager.saveMemo(this, newMemo)) {
                    Toast.makeText(this, "备忘录已安全加密", Toast.LENGTH_SHORT).show()
                }
            }

            memoEditText.apply {
                isFocusable = false
                isFocusableInTouchMode = false
                isClickable = false
                isCursorVisible = false
                setBackgroundResource(0)
            }
            
            editBtn.visibility = View.VISIBLE
            saveBtn.visibility = View.GONE
            
            val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            imm.hideSoftInputFromWindow(memoEditText.windowToken, 0)
        }

        // 快速响应事件绑定
        editBtn.setOnClickListener { enterEditMode() }
        saveBtn.setOnClickListener { 
            exitEditMode(true)
            // 保存后关闭对话框
            dialog.dismiss()
        }
        closeBtn.setOnClickListener { dialog.dismiss() }
    }


    // 为EditText添加弹性滚动效果
    private fun setupElasticScrolling(editText: EditText) {
        val scroller = android.widget.OverScroller(this)
        val velocityTracker = android.view.VelocityTracker.obtain()
        var lastY = 0f
        var isScrolling = false
        
        // 计算最大滚动距离的辅助函数
        fun getMaxScrollY(): Int {
            val layout = editText.layout ?: return 0
            val lineCount = layout.lineCount
            if (lineCount == 0) return 0
            
            // 计算内容的总高度
            val contentHeight = layout.getLineTop(lineCount) + editText.paddingTop + editText.paddingBottom
            // 可视区域高度
            val viewHeight = editText.height
            // 最大滚动距离 = 内容高度 - 可视高度
            return kotlin.math.max(0, contentHeight - viewHeight)
        }
        
        // 限制滚动位置在有效范围内
        fun clampScrollY(scrollY: Int): Int {
            val maxScroll = getMaxScrollY()
            return scrollY.coerceIn(0, maxScroll)
        }
        
        editText.setOnTouchListener { view, event ->
            velocityTracker.addMovement(event)
            
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    lastY = event.y
                    scroller.forceFinished(true)
                    isScrolling = false
                    false
                }
                
                android.view.MotionEvent.ACTION_MOVE -> {
                    val deltaY = lastY - event.y
                    if (kotlin.math.abs(deltaY) > 10) {
                        isScrolling = true
                        val newScrollY = clampScrollY(editText.scrollY + deltaY.toInt())
                        editText.scrollTo(0, newScrollY)
                        lastY = event.y
                    }
                    isScrolling
                }
                
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    velocityTracker.computeCurrentVelocity(1000)
                    val velocityY = velocityTracker.yVelocity
                    
                    if (kotlin.math.abs(velocityY) > 500) {
                        // 根据速度启动惯性滚动
                        val startY = editText.scrollY
                        val velocityYInt = (-velocityY).toInt()
                        val maxScrollY = getMaxScrollY()
                        
                        scroller.fling(
                            0, startY,
                            0, velocityYInt,
                            0, 0,
                            0, maxScrollY  // 使用实际的最大滚动距离，不再过度滚动
                        )
                        
                        // 启动滚动动画
                        editText.post(object : Runnable {
                            override fun run() {
                                if (scroller.computeScrollOffset()) {
                                    val clampedY = clampScrollY(scroller.currY)
                                    editText.scrollTo(0, clampedY)
                                    editText.post(this)
                                }
                            }
                        })
                    }
                    
                    velocityTracker.clear()
                    val consumed = isScrolling
                    isScrolling = false
                    consumed
                }
                
                else -> false
            }
        }
    }


    private fun generatePassword() {
        // 修改：使用 binding 访问
        val inputValue = binding.inputChars.text.toString()
        if (inputValue.length != 3) {
            showMessage(getString(R.string.error_input_invalid), isError = true)
            binding.passwordOutput.text = ""
            binding.copyButton.isEnabled = false
            return
        }

        // 隐藏键盘而不清除焦点，避免复制失败
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.inputChars.windowToken, 0)

        try {
            val hash = PasswordGenerator.sha256(inputValue)
            // 获取开关状态
            val includeSymbols = binding.symbolSwitch.isChecked
            val password = PasswordGenerator.generateFromHash(hash, includeSymbols)
            binding.passwordOutput.text = password
            binding.copyButton.isEnabled = true
            
            // 延迟执行复制操作，确保窗口焦点稳定
            binding.root.postDelayed({
                copyPassword(autoCopy = true)
            }, 100)
        } catch (e: Exception) {
            e.printStackTrace()
            showMessage(getString(R.string.error_generate_failed, e.message ?: ""), isError = true)
            binding.passwordOutput.text = ""
            binding.copyButton.isEnabled = false
        }
    }

    private fun clearInput() {
        // 修改：使用 binding 访问
        binding.inputChars.text.clear()
        binding.passwordOutput.text = ""
        binding.copyButton.isEnabled = false
        hideMessage()
        binding.inputChars.requestFocus()
    }

    private fun copyPassword(autoCopy: Boolean = false) {
        val passwordToCopy = binding.passwordOutput.text.toString()
        if (passwordToCopy.isEmpty()) {
            if (!autoCopy) {
                showMessage(getString(R.string.error_empty_password), isError = true)
            }
            return
        }

        try {
            // 检查窗口是否有焦点（Android 10+的剪贴板访问限制）
            if (!hasWindowFocus()) {
                android.util.Log.w("MainActivity", "Window does not have focus, clipboard access may fail")
                // 即使没有焦点也尝试复制，某些设备可能允许
            }
            
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
            if (clipboard == null) {
                throw Exception("无法获取剪贴板服务")
            }
            
            val clip = ClipData.newPlainText("password", passwordToCopy)
            clipboard.setPrimaryClip(clip)
            
            // 验证复制是否成功（可选）
            val clipboardContent = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
            if (clipboardContent != passwordToCopy) {
                android.util.Log.w("MainActivity", "Clipboard content verification failed")
            }
            
            val successMsg = if (autoCopy) 
                getString(R.string.message_copy_success) 
            else 
                getString(R.string.toast_password_copied, passwordToCopy)
                
            showMessage(successMsg, isError = false)
        } catch (e: Exception) {
            e.printStackTrace()
            android.util.Log.e("MainActivity", "Clipboard copy failed: ${e.message}", e)
            showMessage(getString(R.string.error_copy_failed), isError = true)
        }
    }

    private fun showMessage(message: String, isError: Boolean) {
        // 修改：使用 binding 访问
        binding.messageTextView.visibility = View.VISIBLE
        binding.messageTextView.text = message
        if (isError) {
            binding.messageTextView.setBackgroundColor(ContextCompat.getColor(this, R.color.error_background))
            binding.messageTextView.setTextColor(ContextCompat.getColor(this, R.color.error_text))
        } else {
            binding.messageTextView.setBackgroundColor(ContextCompat.getColor(this, R.color.success_background))
            binding.messageTextView.setTextColor(ContextCompat.getColor(this, R.color.success_text))
        }
    }

    private fun hideMessage() {
        // 修改：使用 binding 访问
        binding.messageTextView.visibility = View.GONE
    }
    
    // 加载用户头像
    private fun loadUserAvatar() {
        val avatar = UserManager.loadAvatar()
        if (avatar != null) {
            binding.userAvatarImageView.setImageBitmap(avatar)
        }
    }
    // 显示用户菜单
    private fun showUserMenu(view: View) {
        val popupMenu = PopupMenu(this, view)
        
        popupMenu.menu.add(0, 1, 1, "更换头像")
        popupMenu.menu.add(0, 2, 2, "锁定应用")
        
        popupMenu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> {
                    showAvatarSelectionDialog()
                    true
                }
                2 -> {
                    handleLock()
                    true
                }
                else -> false
            }
        }
        
        popupMenu.show()
    }

    // 显示头像选择对话框
    private fun showAvatarSelectionDialog() {
        val options = arrayOf<CharSequence>("从相册选择", "拍照", "取消")
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("选择头像")
            .setItems(options) { dialog, item ->
                when (item) {
                    0 -> {
                        val intent = Intent(Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                        startActivityForResult(intent, REQ_GALLERY)
                    }
                    1 -> {
                        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            openCamera()
                        } else {
                            androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.CAMERA), PERM_CAMERA)
                        }
                    }
                    2 -> dialog.dismiss()
                }
            }
            .show()
    }

    private fun openCamera() {
        val intent = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
        startActivityForResult(intent, REQ_CAMERA)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERM_CAMERA && grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            openCamera()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK) {
            when (requestCode) {
                REQ_GALLERY -> {
                    val uri = data?.data
                    if (uri != null) {
                        try {
                            val bitmap = android.provider.MediaStore.Images.Media.getBitmap(contentResolver, uri)
                            binding.userAvatarImageView.setImageBitmap(bitmap)
                            UserManager.saveAvatar(bitmap)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
                REQ_CAMERA -> {
                    val bitmap = data?.extras?.get("data") as? android.graphics.Bitmap
                    if (bitmap != null) {
                        binding.userAvatarImageView.setImageBitmap(bitmap)
                        UserManager.saveAvatar(bitmap)
                    }
                }
            }
        }
    }

    // 处理锁定应用
    private fun handleLock() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }


}

/**
 * 密码生成器对象（已优化）
 */
object PasswordGenerator {
    private val charset = mapOf(
        "letters" to "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz",
        "digits" to "0123456789",
        "symbols" to "?!:<>=&,._-/+*"
    )

    fun sha256(input: String): String {
        val bytes = input.toByteArray(Charsets.UTF_8)
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)

        // 优化：使用 joinToString 替代 fold，效率更高
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generateFromHash(hash: String, includeSymbols: Boolean = true): String {
        val password = mutableListOf<Char>()
        var hashIndex = 0

        val charCounts = if (includeSymbols) {
            listOf(
                Pair(charset["letters"]!!, 4),
                Pair(charset["digits"]!!, 4),
                Pair(charset["symbols"]!!, 2)
            )
        } else {
            listOf(
                Pair(charset["letters"]!!, 8),
                Pair(charset["digits"]!!, 2)
            )
        }

        charCounts.forEach { (pool, count) ->
            for (i in 0 until count) {
                val hex = hash.substring(hashIndex, hashIndex + 2)
                val value = hex.toInt(16)
                val index = value % pool.length
                password.add(pool[index])
                hashIndex = (hashIndex + 2) % hash.length
            }
        }

        hashIndex = 0
        // 随机打乱 (Fisher-Yates shuffle)
        for (i in password.size - 1 downTo 1) {
            val hex = hash.substring(hashIndex, hashIndex + 2)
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