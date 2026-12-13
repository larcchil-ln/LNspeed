package com.example.network

import com.example.data.database.SpeedtestResultEntity
import com.example.data.repository.SpeedtestHistoryRepository
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink

enum class SpeedtestPhase {
  IDLE,
  CONNECTING,
  LATENCY,
  DOWNLOAD,
  UPLOAD,
  COMPLETED,
  ERROR,
}

data class SpeedtestServer(
  val name: String,
  val host: String,
  val pingUrl: String,
  val downloadUrl: String,
  val uploadUrl: String,
)

data class SpeedtestState(
  val phase: SpeedtestPhase = SpeedtestPhase.IDLE,
  val progress: Float = 0f,
  val currentMbps: Double = 0.0,
  val pingMs: Double? = null,
  val jitterMs: Double? = null,
  val downloadMbps: Double? = null,
  val uploadMbps: Double? = null,
  val dataUsedBytes: Long = 0L,
  val serverHost: String = "",
  val networkType: ConnectionType = ConnectionType.OFFLINE,
  val errorMessage: String? = null,
)

class SpeedtestEngine(
  private val networkInfoProvider: NetworkInfoProvider,
  private val historyRepository: SpeedtestHistoryRepository,
) {
  companion object {
    private val SERVERS =
      listOf(
        SpeedtestServer(
          name = "Cloudflare Edge",
          host = "speed.cloudflare.com",
          pingUrl = "https://speed.cloudflare.com/__down?bytes=0",
          downloadUrl = "https://speed.cloudflare.com/__down?bytes=25000000",
          uploadUrl = "https://speed.cloudflare.com/__up",
        ),
        SpeedtestServer(
          name = "LibreSpeed Public",
          host = "librespeed.org",
          pingUrl = "https://librespeed.org/backend/empty.php",
          downloadUrl = "https://librespeed.org/backend/garbage.php?ckSize=16",
          uploadUrl = "https://librespeed.org/backend/empty.php",
        ),
      )

    private const val PING_SAMPLES = 8
    private const val DOWNLOAD_DURATION_MS = 7000L
    private const val UPLOAD_DURATION_MS = 7000L
    private const val WARMUP_MS = 450L
    private const val DOWNLOAD_STREAMS = 3
    private const val UPLOAD_STREAMS = 2
  }

  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .callTimeout(20, TimeUnit.SECONDS)
      .retryOnConnectionFailure(false)
      .build()

  private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null

  private val _state = MutableStateFlow(SpeedtestState())
  val state: StateFlow<SpeedtestState> = _state.asStateFlow()

  fun startTest() {
    if (activeJob?.isActive == true) return
    activeJob = engineScope.launch { runSpeedtest() }
  }

  fun cancelTest() {
    activeJob?.cancel()
    activeJob = null
    client.dispatcher.cancelAll()
    _state.value = SpeedtestState(phase = SpeedtestPhase.IDLE)
  }

  private suspend fun runSpeedtest() {
    val conn = networkInfoProvider.readCurrentConnectionType()
    if (!conn.isConnected) {
      _state.value =
        SpeedtestState(
          phase = SpeedtestPhase.ERROR,
          networkType = conn,
          errorMessage = "No active internet connection detected.",
        )
      return
    }

    var totalBytesUsed = 0L
    _state.value =
      SpeedtestState(phase = SpeedtestPhase.CONNECTING, progress = 0.04f, networkType = conn)

    try {
      // 1. Select reachable server
      val server = selectReachableServer()
      _state.value =
        _state.value.copy(
          phase = SpeedtestPhase.LATENCY,
          serverHost = server.host,
          progress = 0.10f,
        )

      // 2. Measure Ping & Jitter over real HTTP RTT probes
      val (pingMs, jitterMs) = measureLatencyAndJitter(server.pingUrl)
      _state.value =
        _state.value.copy(
          pingMs = pingMs,
          jitterMs = jitterMs,
          progress = 0.22f,
          phase = SpeedtestPhase.DOWNLOAD,
          currentMbps = 0.0,
        )

      // 3. Measure Download throughput (Mbps)
      val (downMbps, downBytes) = measureDownload(server.downloadUrl, totalBytesUsed)
      totalBytesUsed += downBytes
      _state.value =
        _state.value.copy(
          downloadMbps = downMbps,
          dataUsedBytes = totalBytesUsed,
          progress = 0.62f,
          phase = SpeedtestPhase.UPLOAD,
          currentMbps = 0.0,
        )

      // 4. Measure Upload throughput (Mbps)
      val (upMbps, upBytes) = measureUpload(server.uploadUrl, totalBytesUsed)
      totalBytesUsed += upBytes

      val resultEntity =
        SpeedtestResultEntity(
          timestamp = System.currentTimeMillis(),
          networkType = conn.name,
          pingMs = pingMs,
          jitterMs = jitterMs,
          downloadMbps = downMbps,
          uploadMbps = upMbps,
          dataUsedBytes = totalBytesUsed,
          serverHost = server.host,
        )
      historyRepository.saveResult(resultEntity)

      _state.value =
        SpeedtestState(
          phase = SpeedtestPhase.COMPLETED,
          progress = 1f,
          currentMbps = downMbps,
          pingMs = pingMs,
          jitterMs = jitterMs,
          downloadMbps = downMbps,
          uploadMbps = upMbps,
          dataUsedBytes = totalBytesUsed,
          serverHost = server.host,
          networkType = conn,
        )
    } catch (ce: CancellationException) {
      client.dispatcher.cancelAll()
      throw ce
    } catch (e: Exception) {
      client.dispatcher.cancelAll()
      _state.value =
        _state.value.copy(
          phase = SpeedtestPhase.ERROR,
          dataUsedBytes = totalBytesUsed,
          errorMessage = e.message ?: "Unable to reach speedtest server.",
        )
    }
  }

  private fun selectReachableServer(): SpeedtestServer {
    var lastError: Exception? = null
    for (server in SERVERS) {
      try {
        val req =
          Request.Builder()
            .url(server.pingUrl)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("User-Agent", "LNSpeed-Android/1.0")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
          if (resp.isSuccessful) {
            resp.body?.bytes()
            return server
          }
        }
      } catch (e: Exception) {
        lastError = e
      }
    }
    throw IOException(lastError?.message ?: "All speedtest servers unreachable.")
  }

  private suspend fun measureLatencyAndJitter(pingUrl: String): Pair<Double, Double> =
    coroutineScope {
      val samples = mutableListOf<Double>()
      for (i in 0 until PING_SAMPLES) {
        if (!isActive) throw CancellationException()
        val req =
          Request.Builder()
            .url(pingUrl)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("User-Agent", "LNSpeed-Android/1.0")
            .get()
            .build()
        val startNs = System.nanoTime()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} during ping")
          resp.body?.bytes()
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        samples.add(elapsedMs)

        val currentMedian = median(samples)
        _state.value =
          _state.value.copy(
            pingMs = currentMedian,
            progress = 0.10f + (0.12f * ((i + 1).toFloat() / PING_SAMPLES)),
          )
        delay(60L)
      }

      val ping = median(samples)
      val jitter =
        if (samples.size >= 2) {
          var diffSum = 0.0
          for (i in 1 until samples.size) {
            diffSum += abs(samples[i] - samples[i - 1])
          }
          diffSum / (samples.size - 1)
        } else {
          0.0
        }
      ping to jitter
    }

  private suspend fun measureDownload(url: String, baseBytesUsed: Long): Pair<Double, Long> =
    coroutineScope {
      val totalBytes = AtomicLong(0L)
      val steadyBytes = AtomicLong(0L)
      val startMs = System.currentTimeMillis()
      val endMs = startMs + DOWNLOAD_DURATION_MS
      val steadyStartMs = startMs + WARMUP_MS

      val workers =
        (0 until DOWNLOAD_STREAMS).map {
          async(Dispatchers.IO) {
            val buffer = ByteArray(65536)
            while (isActive && System.currentTimeMillis() < endMs) {
              val req =
                Request.Builder()
                  .url(url)
                  .cacheControl(CacheControl.FORCE_NETWORK)
                  .header("User-Agent", "LNSpeed-Android/1.0")
                  .get()
                  .build()
              val call = client.newCall(req)
              try {
                call.execute().use { resp ->
                  if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} on download")
                  val stream = resp.body?.byteStream() ?: throw IOException("Empty download body")
                  while (isActive && System.currentTimeMillis() < endMs) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    totalBytes.addAndGet(read.toLong())
                    if (System.currentTimeMillis() >= steadyStartMs) {
                      steadyBytes.addAndGet(read.toLong())
                    }
                  }
                }
              } catch (e: IOException) {
                if (System.currentTimeMillis() >= endMs) break
                if (totalBytes.get() == 0L) throw e
              }
            }
          }
        }

      val ticker = launch {
        while (isActive) {
          val now = System.currentTimeMillis()
          val elapsed = (now - startMs).coerceAtLeast(1L)
          val fraction = (elapsed.toFloat() / DOWNLOAD_DURATION_MS).coerceIn(0f, 1f)
          val steadyElapsedSec = ((now - steadyStartMs).coerceAtLeast(200L)) / 1000.0
          val bytesForRate =
            if (now > steadyStartMs && steadyBytes.get() > 0L) steadyBytes.get()
            else totalBytes.get()
          val effectiveSec =
            if (now > steadyStartMs && steadyBytes.get() > 0L) steadyElapsedSec
            else elapsed / 1000.0
          val mbps = (bytesForRate * 8.0) / effectiveSec / 1_000_000.0

          _state.value =
            _state.value.copy(
              currentMbps = mbps,
              downloadMbps = mbps,
              dataUsedBytes = baseBytesUsed + totalBytes.get(),
              progress = 0.22f + (0.40f * fraction),
            )
          if (now >= endMs) break
          delay(120L)
        }
      }

      workers.awaitAll()
      ticker.cancel()

      val downloaded = totalBytes.get()
      if (downloaded <= 0L) throw IOException("No download data received from server.")
      val totalDurationSec =
        ((System.currentTimeMillis() - steadyStartMs).coerceAtLeast(500L)) / 1000.0
      val finalBytes = if (steadyBytes.get() > 0L) steadyBytes.get() else downloaded
      val finalMbps = (finalBytes * 8.0) / totalDurationSec / 1_000_000.0
      finalMbps to downloaded
    }

  private suspend fun measureUpload(url: String, baseBytesUsed: Long): Pair<Double, Long> =
    coroutineScope {
      val totalBytes = AtomicLong(0L)
      val steadyBytes = AtomicLong(0L)
      val startMs = System.currentTimeMillis()
      val endMs = startMs + UPLOAD_DURATION_MS
      val steadyStartMs = startMs + WARMUP_MS
      val chunk = ByteArray(32768) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }

      val workers =
        (0 until UPLOAD_STREAMS).map {
          async(Dispatchers.IO) {
            while (isActive && System.currentTimeMillis() < endMs) {
              val body =
                object : RequestBody() {
                  override fun contentType() = "application/octet-stream".toMediaType()

                  override fun writeTo(sink: BufferedSink) {
                    val requestEnd = minOf(endMs, System.currentTimeMillis() + 3500L)
                    while (isActive && System.currentTimeMillis() < requestEnd) {
                      sink.write(chunk)
                      sink.flush()
                      totalBytes.addAndGet(chunk.size.toLong())
                      if (System.currentTimeMillis() >= steadyStartMs) {
                        steadyBytes.addAndGet(chunk.size.toLong())
                      }
                    }
                  }
                }
              val req =
                Request.Builder()
                  .url(url)
                  .cacheControl(CacheControl.FORCE_NETWORK)
                  .header("User-Agent", "LNSpeed-Android/1.0")
                  .post(body)
                  .build()
              try {
                client.newCall(req).execute().use { resp ->
                  if (!resp.isSuccessful && totalBytes.get() == 0L) {
                    throw IOException("HTTP ${resp.code} on upload")
                  }
                }
              } catch (e: IOException) {
                if (System.currentTimeMillis() >= endMs) break
                if (totalBytes.get() == 0L) throw e
              }
            }
          }
        }

      val ticker = launch {
        while (isActive) {
          val now = System.currentTimeMillis()
          val elapsed = (now - startMs).coerceAtLeast(1L)
          val fraction = (elapsed.toFloat() / UPLOAD_DURATION_MS).coerceIn(0f, 1f)
          val steadyElapsedSec = ((now - steadyStartMs).coerceAtLeast(200L)) / 1000.0
          val bytesForRate =
            if (now > steadyStartMs && steadyBytes.get() > 0L) steadyBytes.get()
            else totalBytes.get()
          val effectiveSec =
            if (now > steadyStartMs && steadyBytes.get() > 0L) steadyElapsedSec
            else elapsed / 1000.0
          val mbps = (bytesForRate * 8.0) / effectiveSec / 1_000_000.0

          _state.value =
            _state.value.copy(
              currentMbps = mbps,
              uploadMbps = mbps,
              dataUsedBytes = baseBytesUsed + totalBytes.get(),
              progress = 0.62f + (0.36f * fraction),
            )
          if (now >= endMs) break
          delay(120L)
        }
      }

      workers.awaitAll()
      ticker.cancel()

      val uploaded = totalBytes.get()
      if (uploaded <= 0L) throw IOException("Upload test failed to send data.")
      val totalDurationSec =
        ((System.currentTimeMillis() - steadyStartMs).coerceAtLeast(500L)) / 1000.0
      val finalBytes = if (steadyBytes.get() > 0L) steadyBytes.get() else uploaded
      val finalMbps = (finalBytes * 8.0) / totalDurationSec / 1_000_000.0
      finalMbps to uploaded
    }

  private fun median(values: List<Double>): Double {
    if (values.isEmpty()) return 0.0
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 0) {
      (sorted[mid - 1] + sorted[mid]) / 2.0
    } else {
      sorted[mid]
    }
  }
}
