package org.canalweb.ollamaapp.utils

import android.util.Log
import org.canalweb.ollamaapp.BuildConfig

object Logger {
    fun d(tag: String, msg: String) {
        if (BuildConfig.DEBUG) Log.d(tag, msg)
    }

    fun w(tag: String, msg: String, e: Throwable? = null) {
        if (BuildConfig.DEBUG) Log.w(tag, msg, e) else if (e != null) Log.w(tag, msg)
    }

    fun e(tag: String, msg: String, e: Throwable? = null) {
        Log.e(tag, msg, e)
    }
}
