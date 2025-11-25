package com.example.soundmeter

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlin.math.log10
import kotlin.math.sqrt

class SoundMeterActivity : ComponentActivity() {

    private var audioRecord: AudioRecord? = null
    private var isRecording = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestMicPermission()

        setContent {
            MaterialTheme {
                SoundMeterUI()
            }
        }
    }

    // 请求录音权限
    private fun requestMicPermission() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECORD_AUDIO),
                1
            )
        }
    }

    @Composable
    fun SoundMeterUI() {
        var decibel by remember { mutableFloatStateOf(0f) }
        val threshold = 80f  // dB 阈值

        LaunchedEffect(Unit) {
            startRecording { dB -> decibel = dB }
        }

        val barColor = when {
            decibel > threshold -> Color.Red
            decibel > 60 -> Color.Yellow
            else -> Color.Green
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Sound Level", style = MaterialTheme.typography.titleLarge)

            Spacer(Modifier.height(16.dp))

            Text(
                "${decibel.toInt()} dB",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold)
            )

            Spacer(Modifier.height(24.dp))

            // 可视化条状音量 meter
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .background(Color.LightGray, RoundedCornerShape(12.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((decibel / 120f).coerceIn(0f, 1f))
                        .background(barColor, RoundedCornerShape(12.dp))
                )
            }

            Spacer(Modifier.height(24.dp))

            if (decibel > threshold) {
                Text("⚠ Noise Too Loud!", color = Color.Red)
            }
        }
    }

    // 后台录音
    private suspend fun startRecording(onValue: (Float) -> Unit) {
        withContext(Dispatchers.IO) {
            val sampleRate = 44100

            val bufferSize = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )

            val buffer = ShortArray(bufferSize)

            audioRecord?.startRecording()
            isRecording = true

            while (isRecording) {
                val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                if (read > 0) {
                    val rms = calculateRMS(buffer)
                    val dB = 20 * log10(rms / 32767f + 1e-6f) + 90 // 补偿
                    onValue(dB)
                }
            }
        }
    }

    // RMS → 分贝
    private fun calculateRMS(data: ShortArray): Float {
        var sum = 0f
        for (s in data) sum += s * s
        return sqrt(sum / data.size)
    }

    override fun onDestroy() {
        super.onDestroy()
        isRecording = false
        audioRecord?.stop()
        audioRecord?.release()
    }
}