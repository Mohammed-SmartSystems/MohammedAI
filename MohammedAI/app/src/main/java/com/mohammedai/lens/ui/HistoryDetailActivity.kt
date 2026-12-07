package com.mohammedai.lens.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.mohammedai.lens.MohammedAiApp
import com.mohammedai.lens.R
import com.mohammedai.lens.data.local.LensResultEntity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryDetailActivity : AppCompatActivity() {

    private var currentItem: LensResultEntity? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history_detail)

        val id = intent.getLongExtra(EXTRA_RESULT_ID, -1L)
        if (id <= 0L) {
            finish()
            return
        }

        val container = (application as MohammedAiApp).container
        val ivImage = findViewById<ImageView>(R.id.ivDetailImage)
        val tvTitle = findViewById<TextView>(R.id.tvDetailTitle)
        val tvDate = findViewById<TextView>(R.id.tvDetailDate)
        val tvAnalysis = findViewById<TextView>(R.id.tvDetailAnalysis)
        val tvOcr = findViewById<TextView>(R.id.tvDetailOcr)
        val tvSources = findViewById<TextView>(R.id.tvDetailSources)

        lifecycleScope.launch {
            val item = container.historyRepository.getById(id)
            if (item == null) {
                finish()
                return@launch
            }
            currentItem = item
            tvTitle.text = item.title
            tvDate.text = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                .format(Date(item.createdAtMillis))
            tvAnalysis.text = buildString {
                appendLine(item.summary)
                if (item.explanation.isNotBlank()) {
                    appendLine()
                    appendLine("💡 ${item.explanation}")
                }
                if (item.translation.isNotBlank()) {
                    appendLine()
                    appendLine("🌐 ${item.translation}")
                }
            }.trim()
            tvOcr.text = item.ocrText.ifBlank { getString(R.string.no_text_detected) }
            tvSources.text = item.sourcesText.ifBlank { getString(R.string.no_sources_found) }
            BitmapFactory.decodeFile(item.imagePath)?.let { ivImage.setImageBitmap(it) }
        }

        findViewById<Button>(R.id.btnDetailCopy).setOnClickListener {
            val item = currentItem ?: return@setOnClickListener
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("MOHAMMED_AI", "${item.title}\n${item.summary}\n${item.ocrText}"))
            Toast.makeText(this, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnDetailShare).setOnClickListener {
            val item = currentItem ?: return@setOnClickListener
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, item.title)
                putExtra(Intent.EXTRA_TEXT, "${item.title}\n\n${item.summary}\n\n${item.sourcesText}")
            }
            startActivity(Intent.createChooser(shareIntent, getString(R.string.btn_share)))
        }

        findViewById<Button>(R.id.btnDetailDelete).setOnClickListener {
            val item = currentItem ?: return@setOnClickListener
            lifecycleScope.launch {
                container.historyRepository.deleteResult(item)
                finish()
            }
        }
    }

    companion object {
        const val EXTRA_RESULT_ID = "extra_result_id"
    }
}
