package com.apkplayer.app.engine

import android.content.Context
import com.apkplayer.app.ApkResult

/** Add a container engine (VirtualApp etc.) by implementing this and swapping it in MainActivity. */
interface PlayEngine {
    val name: String
    /** Returns null on success, or an error message. */
    fun play(ctx: Context, apk: ApkResult): String?
}
