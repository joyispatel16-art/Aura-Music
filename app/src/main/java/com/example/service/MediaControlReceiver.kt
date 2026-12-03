package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.view.KeyEvent

class MediaControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Intent.ACTION_MEDIA_BUTTON == intent.action) {
            val keyEvent = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
            if (keyEvent != null && keyEvent.action == KeyEvent.ACTION_DOWN) {
                val serviceIntent = Intent(context, MusicPlaybackService::class.java)
                when (keyEvent.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        serviceIntent.action = MusicPlaybackService.ACTION_PLAY
                        context.startService(serviceIntent)
                    }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        serviceIntent.action = MusicPlaybackService.ACTION_PAUSE
                        context.startService(serviceIntent)
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> {
                        // Forward to toggle
                        serviceIntent.action = MusicPlaybackService.ACTION_TOGGLE
                        context.startService(serviceIntent)
                    }
                    KeyEvent.KEYCODE_MEDIA_NEXT -> {
                        serviceIntent.action = MusicPlaybackService.ACTION_NEXT
                        context.startService(serviceIntent)
                    }
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                        serviceIntent.action = MusicPlaybackService.ACTION_PREV
                        context.startService(serviceIntent)
                    }
                    KeyEvent.KEYCODE_MEDIA_STOP -> {
                        serviceIntent.action = MusicPlaybackService.ACTION_STOP
                        context.startService(serviceIntent)
                    }
                }
            }
        }
    }
}
