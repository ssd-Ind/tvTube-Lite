package com.tvtube.app

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.PictureInPictureParams
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.speech.RecognizerIntent
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Log
import android.util.Rational
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class TvTubeBridge(
    private val activity: MainActivity,
    private val onVoiceQueryReady: (String) -> Unit,
    private val onSearchDialogClosed: () -> Unit = {},
    private val onPlaybackProgressCallback: (String, Double, Boolean) -> Unit = { _, _, _ -> },
    private val onSettingsConfigCallback: (String) -> Unit = {}
) {
    @Volatile
    private var pendingVoiceResult: String = ""
    private var activeSearchDialog: Dialog? = null

    companion object {
        const val VOICE_SEARCH_REQUEST_CODE = 0x5653
    }

    fun onVoiceSearchResult(resultCode: Int, data: Intent?) {
        if (resultCode != Activity.RESULT_OK || data == null) return
        val results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val query = results?.firstOrNull()?.trim().orEmpty()
        if (query.isNotEmpty()) {
            pendingVoiceResult = query
            onVoiceQueryReady(query)
        }
    }

    @JavascriptInterface
    fun getVersion(): String {
        return try {
            val info = activity.packageManager.getPackageInfo(activity.packageName, 0)
            info.versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    @JavascriptInterface
    fun getArchitecture(): String {
        return Build.SUPPORTED_ABIS.firstOrNull() ?: "armeabi-v7a"
    }

    @JavascriptInterface
    fun installAppFromURL(url: String): Boolean {
        if (url.isBlank()) return false
        Thread {
            try {
                val apkFile = File(activity.cacheDir, "tvtube-update.apk")
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "tvTube-Lite")
                }
                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        input.copyTo(output)
                    }
                }
                conn.disconnect()
                if (!apkFile.exists() || apkFile.length() == 0L) return@Thread

                val contentUri = FileProvider.getUriForFile(
                    activity,
                    "${activity.packageName}.fileprovider",
                    apkFile
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                activity.runOnUiThread {
                    activity.startActivity(installIntent)
                }
            } catch (e: Exception) {
                Log.e("tvTubeUpdater", "Failed to download/install update: ${e.message}", e)
                activity.runOnUiThread {
                    Toast.makeText(activity, "Update download failed", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
        return true
    }

    @JavascriptInterface
    fun onPlaybackProgress(videoId: String, positionSeconds: Double, isWatchPage: Boolean) {
        onPlaybackProgressCallback(videoId, positionSeconds, isWatchPage)
    }

    @JavascriptInterface
    fun updateSettingsConfig(json: String) {
        onSettingsConfigCallback(json)
    }

    @JavascriptInterface
    fun setFrameRate(frameRate: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            activity.runOnUiThread {
                val window = activity.window ?: return@runOnUiThread
                val display = window.decorView.display ?: return@runOnUiThread
                val bestMode = display.supportedModes.minByOrNull { mode ->
                    kotlin.math.abs(mode.refreshRate - frameRate)
                }
                if (bestMode != null && kotlin.math.abs(bestMode.refreshRate - frameRate) < 1.0f) {
                    val params = window.attributes
                    params.preferredDisplayModeId = bestMode.modeId
                    window.attributes = params
                }
            }
        }
    }

    @JavascriptInterface
    fun enterPIP() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            activity.runOnUiThread {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                activity.enterPictureInPictureMode(params)
            }
        }
    }

    @JavascriptInterface
    fun setUserAgent(userAgent: String): Boolean {
        if (userAgent.isBlank()) return false
        activity.runOnUiThread {
            activity.updateUserAgent(userAgent)
        }
        return true
    }

    @JavascriptInterface
    fun hasSystemFeature(featureName: String): Boolean {
        return activity.packageManager.hasSystemFeature(featureName)
    }

    @JavascriptInterface
    fun showAlertDialog(title: String, message: String) {
        activity.runOnUiThread {
            AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    @JavascriptInterface
    fun startVoiceSearch(): Boolean {
        pendingVoiceResult = ""
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Search tvTube")
        }
        activity.runOnUiThread {
            try {
                @Suppress("DEPRECATION")
                activity.startActivityForResult(intent, VOICE_SEARCH_REQUEST_CODE)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(
                    activity,
                    "Voice search service not available on this Fire TV",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        return true
    }

    @JavascriptInterface
    fun openNativeSearchKeyboard() {
        activity.runOnUiThread {
            if (activeSearchDialog?.isShowing == true) {
                return@runOnUiThread
            }

            val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

            val editText = object : EditText(activity) {
                override fun onKeyPreIme(keyCode: Int, event: KeyEvent?): Boolean {
                    if (keyCode == KeyEvent.KEYCODE_BACK) {
                        if (event?.action == KeyEvent.ACTION_UP) {
                            imm?.hideSoftInputFromWindow(windowToken, 0)
                            activeSearchDialog?.let {
                                if (it.isShowing) it.dismiss()
                            }
                        }
                        return true
                    }
                    return super.onKeyPreIme(keyCode, event)
                }
            }.apply {
                hint = ""
                setTextColor(Color.WHITE)
                setHintTextColor(Color.LTGRAY)
                setBackgroundColor(Color.parseColor("#1A1D26"))
                setPadding(36, 24, 36, 24)
                textSize = 20f
                inputType = InputType.TYPE_CLASS_TEXT
                imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
                setSingleLine(true)
                isFocusable = true
                isFocusableInTouchMode = true
            }

            val container = FrameLayout(activity).apply {
                setPadding(48, 32, 48, 16)
                addView(
                    editText,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            val dialog = Dialog(activity).apply {
                requestWindowFeature(Window.FEATURE_NO_TITLE)
                setContentView(container)
                setCancelable(true)
                setCanceledOnTouchOutside(true)
                window?.apply {
                    setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                    setLayout(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    setGravity(Gravity.TOP)
                    setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
                }
            }
            activeSearchDialog = dialog

            val hideKeyboard = {
                imm?.hideSoftInputFromWindow(editText.windowToken, 0)
            }

            var lastNonEmptyText = ""
            var submitted = false
            editText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val t = s?.toString()?.trim().orEmpty()
                    if (t.isNotEmpty()) {
                        lastNonEmptyText = t
                    }
                }
            })

            fun submitAndClose(source: String) {
                if (submitted) return
                submitted = true
                editText.postDelayed({
                    val q = editText.text?.toString()?.trim().orEmpty().ifEmpty { lastNonEmptyText }
                    Log.i("tvTubeSearch", "submit($source) q='$q'")
                    hideKeyboard()
                    if (dialog.isShowing) dialog.dismiss()
                    if (q.isNotEmpty()) onVoiceQueryReady(q)
                }, 80)
            }

            editText.setOnEditorActionListener { _, actionId, event ->
                val isSubmitAction = actionId == EditorInfo.IME_ACTION_SEARCH ||
                    actionId == EditorInfo.IME_ACTION_DONE ||
                    actionId == EditorInfo.IME_ACTION_GO ||
                    actionId == EditorInfo.IME_ACTION_NEXT ||
                    actionId == EditorInfo.IME_ACTION_SEND ||
                    actionId == EditorInfo.IME_NULL ||
                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER)
                if (isSubmitAction) {
                    submitAndClose("editorAction:$actionId")
                    true
                } else {
                    false
                }
            }

            editText.setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_UP &&
                    (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
                ) {
                    submitAndClose("key:$keyCode")
                    true
                } else {
                    false
                }
            }

            dialog.setOnDismissListener {
                hideKeyboard()
                if (activeSearchDialog === dialog) {
                    activeSearchDialog = null
                }
                onSearchDialogClosed()
            }
            dialog.setOnCancelListener {
                hideKeyboard()
            }

            dialog.setOnShowListener {
                editText.requestFocus()
                editText.requestFocusFromTouch()
                @Suppress("DEPRECATION")
                imm?.showSoftInput(editText, InputMethodManager.SHOW_FORCED)
                editText.postDelayed({
                    if (dialog.isShowing && !submitted) {
                        editText.requestFocus()
                        @Suppress("DEPRECATION")
                        imm?.showSoftInput(editText, InputMethodManager.SHOW_FORCED)
                    }
                }, 120)
            }
            dialog.show()
        }
    }

    @JavascriptInterface
    fun consumeVoiceSearchResult(): String {
        val result = pendingVoiceResult
        pendingVoiceResult = ""
        return result
    }
}
