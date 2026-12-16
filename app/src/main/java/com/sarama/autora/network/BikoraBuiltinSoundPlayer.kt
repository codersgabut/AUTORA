package com.sarama.autora.network

import android.content.ContentResolver
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import com.sarama.autora.R

/**
 * Pemutar audio mandiri untuk suara peringatan dan pengingat bawaan aplikasi Bikora SmartKey.
 * Menghindari pemakaian nada dering/alarm sistem HP dan menggunakan audio murni aplikasi.
 */
object BikoraBuiltinSoundPlayer {

    @Volatile
    private var activePlayer: MediaPlayer? = null
    private val playerLock = Any()

    /**
     * Mengembalikan URI sumber daya bawaan aplikasi (res/raw) untuk saluran notifikasi Android.
     */
    fun getSoundUri(context: Context, rawResId: Int): Uri {
        val entryName = runCatching { context.resources.getResourceEntryName(rawResId) }.getOrNull()
        return if (!entryName.isNullOrBlank()) {
            Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/raw/$entryName")
        } else {
            Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$rawResId")
        }
    }

    /**
     * Memutar sirine peringatan bahaya bawaan aplikasi (Mode Aman dipaksa ON).
     */
    fun playAlarm(context: Context) {
        playSound(
            context = context,
            rawResId = R.raw.bikora_alarm,
            usage = AudioAttributes.USAGE_ALARM
        )
    }

    /**
     * Memutar nada pengingat bawaan aplikasi (Anti-Lupa walk-away, pemanasan selesai, baterai kritis).
     */
    fun playReminder(context: Context) {
        playSound(
            context = context,
            rawResId = R.raw.bikora_reminder,
            usage = AudioAttributes.USAGE_NOTIFICATION
        )
    }

    /**
     * Memutar nada konfirmasi halus bawaan aplikasi (Auto Start atau status).
     */
    fun playChirp(context: Context) {
        playSound(
            context = context,
            rawResId = R.raw.bikora_chirp,
            usage = AudioAttributes.USAGE_ASSISTANCE_SONIFICATION
        )
    }

    /**
     * Menghentikan semua pemutaran suara yang sedang aktif.
     */
    fun stopAll() {
        synchronized(playerLock) {
            runCatching {
                activePlayer?.apply {
                    if (isPlaying) {
                        stop()
                    }
                    reset()
                    release()
                }
            }
            activePlayer = null
        }
    }

    private fun playSound(context: Context, rawResId: Int, usage: Int) {
        val appContext = context.applicationContext
        synchronized(playerLock) {
            stopAll()
            var afd: AssetFileDescriptor? = null
            var createdPlayer: MediaPlayer? = null
            try {
                afd = appContext.resources.openRawResourceFd(rawResId) ?: return
                val player = MediaPlayer()
                createdPlayer = player
                player.apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setUsage(usage)
                            .build()
                    )
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    setOnCompletionListener { mp ->
                        synchronized(playerLock) {
                            runCatching {
                                mp.reset()
                                mp.release()
                            }
                            if (activePlayer === mp) {
                                activePlayer = null
                            }
                        }
                    }
                    setOnErrorListener { mp, _, _ ->
                        synchronized(playerLock) {
                            runCatching {
                                mp.reset()
                                mp.release()
                            }
                            if (activePlayer === mp) {
                                activePlayer = null
                            }
                        }
                        true
                    }
                    prepare()
                    start()
                }
                activePlayer = player
                createdPlayer = null
            } catch (_: Throwable) {
                // Release player cleanly on prepare()/start() failure to prevent audio handle leak
                runCatching {
                    createdPlayer?.reset()
                    createdPlayer?.release()
                }
            } finally {
                runCatching { afd?.close() }
            }
        }
    }
}
