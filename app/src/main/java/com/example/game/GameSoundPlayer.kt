package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.sin

object GameSoundPlayer {
    var isMuted = false

    fun playTone(frequency: Float, durationMs: Int, volume: Float = 0.5f) {
        if (isMuted) return
        Thread {
            try {
                val sampleRate = 22050
                val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
                val sample = DoubleArray(numSamples)
                val generatedSnd = ByteArray(2 * numSamples)

                for (i in 0 until numSamples) {
                    sample[i] = sin(2 * Math.PI * i / (sampleRate / frequency))
                }

                var idx = 0
                for (dVal in sample) {
                    val valShort = (dVal * 32767 * volume).toInt().toShort()
                    generatedSnd[idx++] = (valShort.toInt() and 0x00ff).toByte()
                    generatedSnd[idx++] = ((valShort.toInt() and 0xff00) ushr 8).toByte()
                }

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(generatedSnd.size)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(generatedSnd, 0, generatedSnd.size)
                audioTrack.play()
                Thread.sleep(durationMs.toLong() + 30)
                audioTrack.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    fun playEat() {
        playTone(523.25f, 60, 0.4f) // C5 beep
    }

    fun playSpecialEat() {
        Thread {
            try {
                playTone(523.25f, 50, 0.4f)
                Thread.sleep(50)
                playTone(659.25f, 50, 0.4f)
                Thread.sleep(50)
                playTone(783.99f, 80, 0.4f)
            } catch (e: Exception) {}
        }.start()
    }

    fun playGift() {
        Thread {
            try {
                playTone(587.33f, 40, 0.5f) // D5
                Thread.sleep(40)
                playTone(698.46f, 40, 0.5f) // F5
                Thread.sleep(40)
                playTone(880.00f, 40, 0.5f) // A5
                Thread.sleep(40)
                playTone(1046.50f, 100, 0.5f) // C6
            } catch (e: Exception) {}
        }.start()
    }

    fun playPowerup() {
        playTone(880.00f, 120, 0.5f) // A5
    }

    fun playBoost() {
        playTone(329.63f, 40, 0.25f) // E4
    }

    fun playDeath() {
        Thread {
            try {
                playTone(220f, 80, 0.6f)
                Thread.sleep(80)
                playTone(147f, 80, 0.6f)
                Thread.sleep(80)
                playTone(98f, 200, 0.6f)
            } catch (e: Exception) {}
        }.start()
    }
}
