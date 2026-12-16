package com.apkplayer.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import com.apkplayer.app.engine.InstallerEngine
import com.apkplayer.app.engine.PlayEngine

class MainActivity : Activity() {

    private val engine: PlayEngine = InstallerEngine()
    private var results: List<ApkResult> = emptyList()
    private lateinit var status: TextView
    private lateinit var list: ListView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val pick = Button(this).apply {
            text = "Select APK folder"
            setOnClickListener {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_FOLDER)
            }
        }
        status = TextView(this).apply { text = "Engine: ${engine.name}" }
        list = ListView(this)

        root.addView(pick)
        root.addView(status)
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        list.setOnItemClickListener { _, _, pos, _ ->
            val r = results[pos]
            if (!r.playable) {
                Toast.makeText(this, r.reason, Toast.LENGTH_LONG).show()
            } else {
                engine.play(this, r)?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_FOLDER || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)

        status.text = "Scanning..."
        Thread {
            val found = try { ApkScanner.scan(this, uri) } catch (e: Exception) { emptyList() }
            runOnUiThread {
                results = found
                status.text = "Engine: ${engine.name} | ${found.count { it.playable }}/${found.size} playable"
                list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, found.map {
                    "${if (it.playable) "[OK]" else "[NO]"} ${it.label}\n${it.reason}"
                })
            }
        }.start()
    }

    companion object { private const val REQ_FOLDER = 1 }
}
