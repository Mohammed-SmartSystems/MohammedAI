package com.mohammedai.lens.ui

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mohammedai.lens.MohammedAiApp
import com.mohammedai.lens.R
import com.mohammedai.lens.capture.MediaProjectionPermissionActivity
import com.mohammedai.lens.capture.SmartLensTileService
import kotlinx.coroutines.launch

/**
 * Setup, Permissions, Backend Configuration & Saved History screen.
 * Intentionally NOT a chat interface.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var tvOverlayStatus: TextView
    private lateinit var etBackendUrl: EditText
    private lateinit var tvHistoryEmpty: TextView
    private lateinit var adapter: HistoryAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val container = (application as MohammedAiApp).container

        tvOverlayStatus = findViewById(R.id.tvOverlayStatus)
        etBackendUrl = findViewById(R.id.etBackendUrl)
        tvHistoryEmpty = findViewById(R.id.tvHistoryEmpty)

        etBackendUrl.setText(container.preferences.backendUrl)

        findViewById<Button>(R.id.btnGrantOverlay).setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        findViewById<Button>(R.id.btnTileGuide).setOnClickListener {
            requestAddQuickSettingsTile()
        }

        findViewById<Button>(R.id.btnStartLensNow).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, R.string.overlay_blocked_fallback, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            startActivity(Intent(this, MediaProjectionPermissionActivity::class.java))
        }

        findViewById<Button>(R.id.btnSaveBackend).setOnClickListener {
            val url = etBackendUrl.text.toString().trim()
            if (url.isNotBlank()) {
                container.preferences.backendUrl = url
                Toast.makeText(this, R.string.backend_saved, Toast.LENGTH_SHORT).show()
            }
        }

        adapter = HistoryAdapter { item ->
            val intent = Intent(this, HistoryDetailActivity::class.java).apply {
                putExtra(HistoryDetailActivity.EXTRA_RESULT_ID, item.id)
            }
            startActivity(intent)
        }

        val rv = findViewById<RecyclerView>(R.id.rvHistory)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        lifecycleScope.launch {
            container.historyRepository.observeHistory().collect { list ->
                adapter.submitList(list)
                tvHistoryEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
        }

        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        val granted = Settings.canDrawOverlays(this)
        tvOverlayStatus.text = getString(
            if (granted) R.string.status_overlay_granted else R.string.status_overlay_missing
        )
        tvOverlayStatus.setTextColor(
            ContextCompat.getColor(
                this,
                if (granted) R.color.lens_primary else R.color.lens_warning
            )
        )
    }

    private fun requestAddQuickSettingsTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = getSystemService(StatusBarManager::class.java)
            sbm?.requestAddTileService(
                ComponentName(this, SmartLensTileService::class.java),
                getString(R.string.tile_label),
                Icon.createWithResource(this, R.drawable.ic_smart_lens_tile),
                mainExecutor
            ) { resultCode ->
                if (resultCode != StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                    showTileManualDialog()
                }
            }
        } else {
            showTileManualDialog()
        }
    }

    private fun showTileManualDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.tile_label)
            .setMessage(R.string.tile_guide_message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }
    }
}
