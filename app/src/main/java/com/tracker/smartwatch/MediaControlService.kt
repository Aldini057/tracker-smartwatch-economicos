package com.tracker.smartwatch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat as MediaNotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaControlService : Service() {

    companion object {
        const val CHANNEL_ID = "tracker_media_session_channel"
        const val NOTIFICATION_ID = 2001
        const val ACTION_START = "com.tracker.smartwatch.ACTION_START_MEDIA"
        const val ACTION_STOP = "com.tracker.smartwatch.ACTION_STOP_MEDIA"
        const val ACTION_UPDATE_PROMPT = "com.tracker.smartwatch.ACTION_UPDATE_PROMPT"
        const val EXTRA_PROMPT = "extra_prompt"

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private var mediaSession: MediaSessionCompat? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var isPlayingState: Boolean = true
    private var currentPrompt: String = "Tracker listo (⏯ / ⏭ / ⏮)"

    override fun onCreate() {
        super.onCreate()
        createChannel()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        setupMediaSession()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_PROMPT -> {
                val prompt = intent.getStringExtra(EXTRA_PROMPT)
                if (!prompt.isNullOrBlank()) {
                    currentPrompt = prompt
                    updateMetadata(currentPrompt, "Usa ⏯ / ⏭ / ⏮ en tu reloj")
                    updateForegroundNotification()
                }
                return START_STICKY
            }
            else -> {
                val prompt = intent?.getStringExtra(EXTRA_PROMPT)
                if (!prompt.isNullOrBlank()) {
                    currentPrompt = prompt
                }
                isRunning = true
                requestAudioFocusAndPrimeSession()
                updateMetadata(currentPrompt, "Usa ⏯ / ⏭ / ⏮ en tu reloj")
                updatePlaybackState(PlaybackStateCompat.STATE_PLAYING)
                startForegroundWithType(buildMediaNotification())
                ReplyStore.appendEntry(this, "MediaSession", "Escucha activada — abre Música en tu reloj")
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        isRunning = false
        ReplyStore.appendEntry(this, "MediaSession", "Escucha detenida")
        focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        mediaSession?.apply {
            isActive = false
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun setupMediaSession() {
        mediaSession = MediaSessionCompat(this, "TrackerSmartwatchMedia").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    isPlayingState = true
                    handleWatchCommand("⏯ PLAY (Opción 1)")
                    updatePlaybackState(PlaybackStateCompat.STATE_PLAYING)
                }

                override fun onPause() {
                    isPlayingState = false
                    handleWatchCommand("⏯ PAUSE (Opción 1)")
                    updatePlaybackState(PlaybackStateCompat.STATE_PAUSED)
                }

                override fun onSkipToNext() {
                    handleWatchCommand("⏭ SIGUIENTE (Opción 2)")
                    updatePlaybackState(
                        if (isPlayingState) PlaybackStateCompat.STATE_PLAYING
                        else PlaybackStateCompat.STATE_PAUSED
                    )
                }

                override fun onSkipToPrevious() {
                    handleWatchCommand("⏮ ANTERIOR (Opción 3)")
                    updatePlaybackState(
                        if (isPlayingState) PlaybackStateCompat.STATE_PLAYING
                        else PlaybackStateCompat.STATE_PAUSED
                    )
                }

                override fun onStop() {
                    isPlayingState = false
                    handleWatchCommand("⏹ STOP")
                    updatePlaybackState(PlaybackStateCompat.STATE_PAUSED)
                }
            })
            isActive = true
        }
    }

    private fun handleWatchCommand(commandLabel: String) {
        ReplyStore.appendEntry(this, "Reloj/Música", commandLabel)
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        updateMetadata("OK: $commandLabel", "Recibido a las $time")
        updateForegroundNotification()
    }

    private fun updatePlaybackState(state: Int) {
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_STOP

        val playbackState = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(state, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1.0f)
            .build()

        mediaSession?.setPlaybackState(playbackState)
    }

    private fun updateMetadata(title: String, subtitle: String) {
        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "Tracker Smartwatch")
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, 60_000L)
            .build()
        mediaSession?.setMetadata(metadata)
    }

    /**
     * Android 8+ routes media button events to the last session that actually played audio.
     * Playing a tiny 120ms silent PCM buffer promotes this MediaSession immediately.
     */
    private fun requestAudioFocusAndPrimeSession() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { }
            .build()
        focusRequest = request
        audioManager?.requestAudioFocus(request)

        try {
            val sampleRate = 44100
            val numSamples = sampleRate / 8 // ~125ms silence
            val silence = ShortArray(numSamples)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferSize = maxOf(minBuf, numSamples * 2)
            val track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(silence, 0, silence.size)
            track.play()
            track.setNotificationMarkerPosition(numSamples)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack?) {
                    try {
                        t?.stop()
                        t?.release()
                    } catch (_: Exception) {
                    }
                }
                override fun onPeriodicNotification(t: AudioTrack?) {}
            })
        } catch (_: Exception) {
            // Safe fallback if audio device is unavailable
        }
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Escucha de botones del reloj (MediaSession)",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mantiene activa la sesión multimedia para recibir ⏯ / ⏭ / ⏮ desde el smartwatch"
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildMediaNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MediaControlService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = mediaSession?.controller?.metadata?.getString(MediaMetadataCompat.METADATA_KEY_TITLE)
            ?: currentPrompt
        val artist = mediaSession?.controller?.metadata?.getString(MediaMetadataCompat.METADATA_KEY_ARTIST)
            ?: "Usa ⏯ / ⏭ / ⏮ en tu reloj"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .addAction(R.drawable.ic_notification, "Detener", stopIntent)
            .setStyle(
                MediaNotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
            )
            .build()
    }

    private fun updateForegroundNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildMediaNotification())
    }

    private fun startForegroundWithType(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }
}
