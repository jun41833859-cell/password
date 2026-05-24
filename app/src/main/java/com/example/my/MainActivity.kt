package com.example.my

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.my.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            val source = ImageDecoder.createSource(contentResolver, it)
            val bitmap = ImageDecoder.decodeBitmap(source)
            binding.userAvatarImageView.setImageBitmap(bitmap)
            UserManager.saveAvatar(bitmap)
        }
    }

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
        bitmap?.let {
            binding.userAvatarImageView.setImageBitmap(it)
            UserManager.saveAvatar(it)
        }
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) {
            cameraLauncher.launch(null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        UserManager.init(this)
        loadUserAvatar()
        
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, PasswordGeneratorFragment())
                .commit()
        }
        
        binding.userAvatarImageView.setOnClickListener { showUserMenu(it) }
    }

    private fun loadUserAvatar() {
        val avatar = UserManager.loadAvatar()
        if (avatar != null) {
            binding.userAvatarImageView.setImageBitmap(avatar)
        }
    }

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

    private fun showAvatarSelectionDialog() {
        val options = arrayOf<CharSequence>("从相册选择", "拍照", "取消")
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("选择头像")
            .setItems(options) { dialog, item ->
                when (item) {
                    0 -> galleryLauncher.launch("image/*")
                    1 -> {
                        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            cameraLauncher.launch(null)
                        } else {
                            permissionLauncher.launch(android.Manifest.permission.CAMERA)
                        }
                    }
                    2 -> dialog.dismiss()
                }
            }
            .show()
    }

    private fun handleLock() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
