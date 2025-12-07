package com.example.tennisreferee

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

class RefereeSystem(private val context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    // Mock court dimensions (normalized 0.0 to 1.0)
    // In a real app, this would be calibrated via UI
    private val courtLeft = 0.1f
    private val courtRight = 0.9f
    private val courtTop = 0.1f
    private val courtBottom = 0.9f

    init {
        tts = TextToSpeech(context, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.e("RefereeSystem", "TTS Language not supported")
            } else {
                isTtsReady = true
            }
        } else {
            Log.e("RefereeSystem", "TTS Initialization failed")
        }
    }

    fun processBallPosition(x: Float, y: Float, zoneId: String = "local") {
        // Logic to determine if ball is OUT
        // This is a simplified 2D check. Real tennis requires 3D tracking and bounce detection.
        
        // Assuming (x,y) is the bounce point normalized to the camera view
        // And assuming the camera view is perfectly aligned with the court (top-down)
        
        // In a real multi-camera setup, we would transform (x,y) from the specific camera's 
        // perspective (Zone) to a global coordinate system.
        // For this demo, we will just log the zone.
        
        val isOut = x < courtLeft || x > courtRight || y < courtTop || y > courtBottom
        
        if (isOut) {
            Log.i("RefereeSystem", "Ball OUT detected in zone: $zoneId")
            callOut()
        } else {
            // Ball is IN, silent or signal
            Log.d("RefereeSystem", "Ball IN at $x, $y in zone: $zoneId")
        }
    }

    fun callOut() {
        if (isTtsReady) {
            // Speak loudly
            val params = android.os.Bundle()
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            tts?.speak("OUT!", TextToSpeech.QUEUE_FLUSH, params, "OUT_ID")
        }
        Log.i("RefereeSystem", "Called OUT!")
    }

    fun callFault() {
        if (isTtsReady) {
            tts?.speak("FAULT!", TextToSpeech.QUEUE_FLUSH, null, "FAULT_ID")
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }
}
