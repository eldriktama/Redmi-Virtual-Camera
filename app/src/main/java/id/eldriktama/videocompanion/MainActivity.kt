package id.eldriktama.videocompanion

import androidx.activity.ComponentActivity
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var videoView: VideoView
    private lateinit var status: TextView
    private lateinit var startLabel: TextView
    private lateinit var endLabel: TextView
    private lateinit var startBar: SeekBar
    private lateinit var endBar: SeekBar
    private var sourceUri: Uri? = null
    private var startSeconds = 0
    private var endSeconds = 0
    private var trimmedFile: File? = null
    private var exporting = false

    private val pickVideo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            loadVideo(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
        }
        root.addView(TextView(this).apply {
            text = "VIDEO COMPANION"
            textSize = 23f
            setTextColor(0xFF172033.toInt())
            setPadding(0, 0, 0, dp(6))
        })
        root.addView(TextView(this).apply {
            text = "Pilih video, potong bagian yang dibutuhkan, lalu bagikan ke WhatsApp atau Telegram."
            textSize = 14f
            setTextColor(0xFF536078.toInt())
        })

        videoView = VideoView(this).apply { setBackgroundColor(0xFF101827.toInt()) }
        root.addView(videoView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)).apply {
            topMargin = dp(18)
        })
        root.addView(button("PILIH VIDEO DARI GALERI") { pickVideo.launch(arrayOf("video/*")) }, buttonParams())

        status = TextView(this).apply {
            text = "Belum ada video dipilih."
            textSize = 13f
            setTextColor(0xFF536078.toInt())
            setPadding(0, dp(12), 0, dp(8))
        }
        root.addView(status)

        startLabel = TextView(this).apply { textSize = 14f; text = "Mulai: 0:00" }
        root.addView(startLabel)
        startBar = SeekBar(this).apply {
            max = 1
            isEnabled = false
            setOnSeekBarChangeListener(seekListener(true))
        }
        root.addView(startBar)

        endLabel = TextView(this).apply { textSize = 14f; text = "Selesai: 0:00" }
        root.addView(endLabel)
        endBar = SeekBar(this).apply {
            max = 1
            progress = 1
            isEnabled = false
            setOnSeekBarChangeListener(seekListener(false))
        }
        root.addView(endBar)

        root.addView(button("PUTAR VIDEO") {
            sourceUri?.let { videoView.setVideoURI(it); videoView.start() } ?: toast("Pilih video terlebih dahulu.")
        }, buttonParams())
        root.addView(button("POTONG VIDEO") { trimVideo() }, buttonParams())
        root.addView(button("BAGIKAN VIDEO") { shareVideo() }, buttonParams())
        root.addView(TextView(this).apply {
            text = "Catatan: video dibagikan sebagai file video biasa, bukan sebagai kamera langsung saat video call."
            textSize = 12f
            setTextColor(0xFF7A5360.toInt())
            setPadding(0, dp(14), 0, 0)
        })
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun loadVideo(uri: Uri) {
        sourceUri = uri
        trimmedFile = null
        videoView.setVideoURI(uri)
        videoView.setOnPreparedListener { player ->
            val seconds = (player.duration / 1000).coerceAtLeast(1)
            startSeconds = 0
            endSeconds = seconds
            startBar.max = seconds
            endBar.max = seconds
            startBar.progress = 0
            endBar.progress = seconds
            startBar.isEnabled = true
            endBar.isEnabled = true
            updateTrimLabels()
            status.text = "Video siap • durasi ${formatTime(seconds)}"
        }
        videoView.setOnErrorListener { _, _, _ ->
            status.text = "Video tidak dapat diputar. Coba format MP4 yang umum."
            true
        }
    }

    private fun seekListener(isStart: Boolean) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
            if (!fromUser) return
            if (isStart) {
                startSeconds = value.coerceAtMost((endSeconds - 1).coerceAtLeast(0))
                startBar.progress = startSeconds
            } else {
                endSeconds = value.coerceAtLeast((startSeconds + 1).coerceAtMost(bar?.max ?: value))
                endBar.progress = endSeconds
            }
            updateTrimLabels()
        }
        override fun onStartTrackingTouch(bar: SeekBar?) {}
        override fun onStopTrackingTouch(bar: SeekBar?) {}
    }

    private fun updateTrimLabels() {
        startLabel.text = "Mulai: ${formatTime(startSeconds)}"
        endLabel.text = "Selesai: ${formatTime(endSeconds)}"
    }

    private fun trimVideo() {
        val input = sourceUri ?: return toast("Pilih video terlebih dahulu.")
        if (exporting) return
        if (endSeconds <= startSeconds) return toast("Rentang potong tidak valid.")
        val output = File(cacheDir, "video_companion_${System.currentTimeMillis()}.mp4")
        val mediaItem = MediaItem.Builder()
            .setUri(input)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startSeconds * 1000L)
                    .setEndPositionMs(endSeconds * 1000L)
                    .build()
            ).build()
        val editedItem = EditedMediaItem.Builder(mediaItem).build()
        exporting = true
        status.text = "Sedang memotong video… jangan tutup aplikasi."
        val transformer = Transformer.Builder(this)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                    exporting = false
                    trimmedFile = output
                    status.text = "Potongan video berhasil dibuat."
                    toast("Video berhasil dipotong.")
                }
                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    exporting = false
                    output.delete()
                    status.text = "Gagal memotong video: ${exportException.errorCodeName}"
                    toast("Format video tidak didukung atau proses gagal.")
                }
            }).build()
        try {
            transformer.start(editedItem, output.absolutePath)
        } catch (_: Exception) {
            exporting = false
            output.delete()
            status.text = "Tidak dapat memulai pemotongan video."
            toast("Gagal memproses video.")
        }
    }

    private fun shareVideo() {
        val file = trimmedFile
        val original = sourceUri
        val shareUri = if (file != null && file.exists()) {
            FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        } else original ?: return toast("Pilih video terlebih dahulu.")
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "video/*"
            putExtra(android.content.Intent.EXTRA_STREAM, shareUri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(android.content.Intent.createChooser(intent, "Bagikan video"))
    }

    private fun button(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 14f
        minHeight = dp(48)
        setOnClickListener { action() }
    }
    private fun buttonParams() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(10) }
    private fun formatTime(seconds: Int): String =
        String.format(Locale.getDefault(), "%d:%02d", seconds / 60, seconds % 60)
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
