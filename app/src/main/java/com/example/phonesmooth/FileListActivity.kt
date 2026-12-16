package com.example.phonesmooth

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File

class FileListActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_LARGE = "large"
        const val MODE_DUP = "dup"
        const val MODE_WA = "wa"
    }

    private lateinit var mode: String
    private val rows = mutableListOf<Row>()
    private lateinit var adapter: FileAdapter

    private lateinit var panelPerm: View
    private lateinit var panelProgress: View
    private lateinit var tvSummary: TextView
    private lateinit var list: RecyclerView
    private lateinit var btnDelete: Button

    @Volatile
    private var cancelled = false
    private var scanning = false
    private var scanned = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_file_list)
        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_LARGE

        findViewById<View>(R.id.headerBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.headerTitle).text = getString(
            when (mode) {
                MODE_DUP -> R.string.title_dup
                MODE_WA -> R.string.title_wa
                else -> R.string.title_large
            }
        )
        findViewById<TextView>(R.id.tvDesc).text = getString(
            when (mode) {
                MODE_DUP -> R.string.desc_dup
                MODE_WA -> R.string.desc_wa
                else -> R.string.desc_large
            }
        )

        panelPerm = findViewById(R.id.panelPerm)
        panelProgress = findViewById(R.id.panelProgress)
        tvSummary = findViewById(R.id.tvSummary)
        list = findViewById(R.id.list)
        btnDelete = findViewById(R.id.btnDelete)

        adapter = FileAdapter(rows, { Utils.fmt(this, it) }, { updateDeleteButton() })
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        findViewById<Button>(R.id.btnGrant).setOnClickListener { requestAccess() }
        btnDelete.setOnClickListener { confirmDelete() }
        updateDeleteButton()
    }

    override fun onResume() {
        super.onResume()
        if (hasAccess()) {
            panelPerm.visibility = View.GONE
            if (!scanning && !scanned) startScan()
        } else {
            panelPerm.visibility = View.VISIBLE
            panelProgress.visibility = View.GONE
            list.visibility = View.GONE
            btnDelete.visibility = View.GONE
            tvSummary.visibility = View.GONE
        }
    }

    override fun onDestroy() {
        cancelled = true
        super.onDestroy()
    }

    private fun hasAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= 30) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ),
                1
            )
        }
    }

    private fun startScan() {
        scanning = true
        panelProgress.visibility = View.VISIBLE
        list.visibility = View.GONE
        btnDelete.visibility = View.GONE
        tvSummary.visibility = View.GONE

        Thread {
            val built = ArrayList<Row>()
            when (mode) {
                MODE_DUP -> {
                    val groups = Scanner.findDuplicates { cancelled }
                    groups.forEachIndexed { gi, g ->
                        built.add(
                            Row(
                                null,
                                getString(R.string.dup_group, gi + 1, g.size, Utils.fmt(this, g[0].length())),
                                false,
                                gi
                            )
                        )
                        g.forEachIndexed { i, f -> built.add(Row(f, null, i > 0, gi)) }
                    }
                }
                MODE_WA -> Scanner.findWhatsAppJunk { cancelled }
                    .forEach { built.add(Row(it, null, false, 0)) }
                else -> Scanner.findLarge { cancelled }
                    .forEach { built.add(Row(it, null, false, 0)) }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                scanning = false
                scanned = true
                rows.clear()
                rows.addAll(built)
                adapter.notifyDataSetChanged()
                panelProgress.visibility = View.GONE
                showResults()
            }
        }.start()
    }

    private fun fileRows(): List<Row> = rows.filter { it.file != null }

    private fun showResults() {
        val files = fileRows()
        tvSummary.visibility = View.VISIBLE
        if (files.isEmpty()) {
            tvSummary.text = getString(R.string.nothing_found)
            list.visibility = View.GONE
            btnDelete.visibility = View.GONE
        } else {
            var total = 0L
            for (r in files) total += r.file?.length() ?: 0L
            tvSummary.text = getString(R.string.scan_done_count, files.size, Utils.fmt(this, total))
            list.visibility = View.VISIBLE
            btnDelete.visibility = View.VISIBLE
        }
        updateDeleteButton()
    }

    private fun selectedFiles(): List<File> =
        rows.filter { it.file != null && it.checked }.mapNotNull { it.file }

    private fun updateDeleteButton() {
        val sel = selectedFiles()
        if (sel.isEmpty()) {
            btnDelete.isEnabled = false
            btnDelete.text = getString(R.string.delete_btn_none)
        } else {
            var total = 0L
            for (f in sel) total += f.length()
            btnDelete.isEnabled = true
            btnDelete.text = getString(R.string.delete_btn, Utils.fmt(this, total))
        }
    }

    private fun confirmDelete() {
        val sel = selectedFiles()
        if (sel.isEmpty()) return

        if (mode == MODE_DUP) {
            val byGroup = fileRows().groupBy { it.group }
            val allSelected = byGroup.values.any { g -> g.size > 1 && g.all { it.checked } }
            if (allSelected) {
                Toast.makeText(this, R.string.dup_keep_one, Toast.LENGTH_LONG).show()
                return
            }
        }

        var total = 0L
        for (f in sel) total += f.length()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm_title)
            .setMessage(getString(R.string.confirm_msg, sel.size, Utils.fmt(this, total)))
            .setPositiveButton(R.string.confirm_yes) { _, _ -> doDelete(sel) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun doDelete(files: List<File>) {
        val label = getString(
            when (mode) {
                MODE_DUP -> R.string.title_dup
                MODE_WA -> R.string.title_wa
                else -> R.string.title_large
            }
        )
        btnDelete.isEnabled = false
        Thread {
            val freed = Scanner.deleteFiles(this, files)
            History.add(this, label, freed)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                rows.removeAll { it.file != null && !it.file.exists() }
                val counts = fileRows().groupingBy { it.group }.eachCount()
                val minPerGroup = if (mode == MODE_DUP) 2 else 1
                val keep = rows.filter { (counts[it.group] ?: 0) >= minPerGroup }
                rows.clear()
                rows.addAll(keep)
                adapter.notifyDataSetChanged()
                showResults()
                Toast.makeText(
                    this,
                    getString(R.string.deleted_toast, Utils.fmt(this, freed)),
                    Toast.LENGTH_LONG
                ).show()
            }
        }.start()
    }
}
