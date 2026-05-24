package com.example.my

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AutoCompleteTextView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.my.databinding.FragmentSecretManagerBinding
import com.example.my.databinding.ItemSecretBinding
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

class SecretManagerFragment : Fragment() {

    private var _binding: FragmentSecretManagerBinding? = null
    private val binding get() = _binding!!
    private lateinit var database: AppDatabase
    private lateinit var adapter: SecretAdapter
    private var allSecrets: List<SecretRecord> = emptyList()
    private val gson = Gson()

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { performExport(it) }
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { performImport(it) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSecretManagerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        database = AppDatabase.getDatabase(requireContext())
        
        // 关键：防止 Fragment 启动时自动弹出键盘
        binding.rootLayout.requestFocus()
        
        setupRecyclerView()
        setupListeners()
        setupInsets()
        loadData()
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            
            binding.toolbar.updatePadding(top = systemBars.top)
            
            val bottomPadding = if (imeInsets.bottom > 0) {
                imeInsets.bottom
            } else {
                systemBars.bottom
            }
            v.updatePadding(bottom = bottomPadding)
            
            insets
        }
    }

    private fun setupRecyclerView() {
        adapter = SecretAdapter(
            onCopy = { code -> copyToClipboard(code) },
            onEdit = { secret -> showAddEditDialog(secret) },
            onDelete = { secret -> deleteSecret(secret) },
            onDetail = { secret -> showDetailDialog(secret) }
        )
        binding.rvSecrets.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSecrets.adapter = adapter
    }

    private fun setupListeners() {
        binding.btnAdd.setOnClickListener { showAddEditDialog() }
        binding.btnBack.setOnClickListener { 
            parentFragmentManager.popBackStack()
        }
        binding.btnExport.setOnClickListener { 
            exportLauncher.launch("secrets_backup_${System.currentTimeMillis()}.json")
        }
        binding.btnImport.setOnClickListener { 
            importLauncher.launch(arrayOf("application/json", "application/octet-stream"))
        }
        
        // 实时搜索：当输入框内容改变时立即执行搜索
        binding.etSearch.doAfterTextChanged {
            performSearch()
        }
    }

    private fun loadData() {
        lifecycleScope.launch {
            database.secretDao().getAllSecrets().collect { secrets ->
                allSecrets = secrets
                performSearch()
            }
        }
    }

    private fun performSearch() {
        val query = binding.etSearch.text.toString()
        if (query.isEmpty()) {
            adapter.submitList(allSecrets)
            return
        }

        try {
            val pattern = Pattern.compile(query, Pattern.CASE_INSENSITIVE)
            val filtered = allSecrets.filter { 
                pattern.matcher(it.appname).find()
            }
            adapter.submitList(filtered)
        } catch (e: Exception) {
            val filtered = allSecrets.filter { 
                it.appname.contains(query, ignoreCase = true)
            }
            adapter.submitList(filtered)
        }
    }

    private fun performExport(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val json = gson.toJson(allSecrets)
                val encryptedJson = CryptoUtils.encrypt(json, CryptoUtils.INTERNAL_KEY)
                requireContext().contentResolver.openOutputStream(uri)?.use { 
                    it.write(encryptedJson.toByteArray())
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), getString(R.string.export_success), Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "导出失败: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun performImport(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                requireContext().contentResolver.openInputStream(uri)?.use { inputStream ->
                    val encryptedJson = inputStream.bufferedReader().use { it.readText() }
                    val json = CryptoUtils.decrypt(encryptedJson, CryptoUtils.INTERNAL_KEY)
                    
                    val type = object : TypeToken<List<SecretRecord>>() {}.type
                    val records: List<SecretRecord> = gson.fromJson(json, type)
                    
                    for (record in records) {
                        database.secretDao().insert(record)
                    }

                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            requireContext(), 
                            getString(R.string.import_success, records.size), 
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), getString(R.string.import_fail), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showAddEditDialog(secret: SecretRecord? = null) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_edit_secret, null)
        val etAppName = dialogView.findViewById<EditText>(R.id.etAppName)
        val etUserName = dialogView.findViewById<AutoCompleteTextView>(R.id.etUserName)
        val etEmail = dialogView.findViewById<AutoCompleteTextView>(R.id.etEmail)
        val etPhone = dialogView.findViewById<AutoCompleteTextView>(R.id.etPhone)
        val etCode = dialogView.findViewById<EditText>(R.id.etCode)
        val etComment = dialogView.findViewById<EditText>(R.id.etComment)

        lifecycleScope.launch {
            setupAutoComplete(etUserName, "username")
            setupAutoComplete(etEmail, "email")
            setupAutoComplete(etPhone, "phone")
        }

        secret?.let {
            etAppName.setText(it.appname)
            etUserName.setText(it.username)
            etEmail.setText(it.email)
            etPhone.setText(it.phone)
            etCode.setText(it.code)
            etComment.setText(it.comment)
        }

        AlertDialog.Builder(requireContext())
            .setTitle(if (secret == null) getString(R.string.btn_add) else getString(R.string.btn_edit))
            .setView(dialogView)
            .setPositiveButton(getString(R.string.save)) { _, _ ->
                val username = etUserName.text.toString()
                val email = etEmail.text.toString()
                val phone = etPhone.text.toString()

                val newSecret = SecretRecord(
                    id = secret?.id ?: java.util.UUID.randomUUID().toString(),
                    appname = etAppName.text.toString(),
                    username = username,
                    email = email,
                    phone = phone,
                    code = etCode.text.toString(),
                    comment = etComment.text.toString(),
                    timestamp = secret?.timestamp ?: System.currentTimeMillis()
                )
                lifecycleScope.launch(Dispatchers.IO) {
                    database.secretDao().insert(newSecret)
                    saveToCommonInputs(username, email, phone)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showDetailDialog(secret: SecretRecord) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_secret_detail, null)
        dialogView.findViewById<TextView>(R.id.detailAppName).text = secret.appname
        dialogView.findViewById<TextView>(R.id.detailUserName).text = secret.username
        dialogView.findViewById<TextView>(R.id.detailEmail).text = secret.email
        dialogView.findViewById<TextView>(R.id.detailPhone).text = secret.phone
        dialogView.findViewById<TextView>(R.id.detailCode).text = secret.code
        dialogView.findViewById<TextView>(R.id.detailComment).text = secret.comment
        
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        dialogView.findViewById<TextView>(R.id.detailTimestamp).text = dateFormat.format(Date(secret.timestamp))

        AlertDialog.Builder(requireContext())
            .setTitle("详细信息")
            .setView(dialogView)
            .setPositiveButton("关闭", null)
            .setNeutralButton("复制 Code") { _, _ -> copyToClipboard(secret.code) }
            .show()
    }

    private suspend fun setupAutoComplete(view: AutoCompleteTextView, type: String) {
        val values = withContext(Dispatchers.IO) {
            database.commonInputDao().getCommonValues(type)
        }
        if (values.isNotEmpty()) {
            val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, values)
            view.setAdapter(adapter)
            view.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) view.showDropDown()
            }
            view.setOnClickListener { view.showDropDown() }
        }
    }

    private suspend fun saveToCommonInputs(username: String, email: String, phone: String) {
        if (username.isNotEmpty()) database.commonInputDao().insert(CommonInput(type = "username", value = username))
        if (email.isNotEmpty()) database.commonInputDao().insert(CommonInput(type = "email", value = email))
        if (phone.isNotEmpty()) database.commonInputDao().insert(CommonInput(type = "phone", value = phone))
    }

    private fun deleteSecret(secret: SecretRecord) {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.delete_confirm_title))
            .setMessage(getString(R.string.delete_confirm_msg))
            .setPositiveButton(getString(R.string.btn_delete)) { _, _ ->
                lifecycleScope.launch(Dispatchers.IO) {
                    database.secretDao().delete(secret)
                }
            }
            .setNegativeButton(getString(R.string.close), null)
            .show()
    }

    private fun copyToClipboard(text: String) {
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("code", text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(requireContext(), getString(R.string.copy_code_success), Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    class SecretAdapter(
        private val onCopy: (String) -> Unit,
        private val onEdit: (SecretRecord) -> Unit,
        private val onDelete: (SecretRecord) -> Unit,
        private val onDetail: (SecretRecord) -> Unit
    ) : RecyclerView.Adapter<SecretAdapter.ViewHolder>() {

        private var items: List<SecretRecord> = emptyList()

        fun submitList(newItems: List<SecretRecord>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val binding = ItemSecretBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ViewHolder(binding)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.binding.tvAppName.text = item.appname
            holder.binding.tvUserName.text = item.username
            holder.binding.tvCode.text = item.code

            holder.binding.btnCopyCode.setOnClickListener { onCopy(item.code) }
            holder.binding.btnEdit.setOnClickListener { onEdit(item) }
            holder.binding.btnDelete.setOnClickListener { onDelete(item) }
            holder.binding.cardContent.setOnClickListener { onDetail(item) }
        }

        override fun getItemCount() = items.size

        class ViewHolder(val binding: ItemSecretBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
