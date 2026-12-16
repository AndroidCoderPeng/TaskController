package com.pengxh.controller.app.view

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.button.MaterialButton
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.pengxh.controller.app.R
import com.pengxh.controller.app.base.KotlinBaseActivity
import com.pengxh.controller.app.databinding.ActivityScanQrCodeBinding
import com.pengxh.controller.app.extensions.show
import com.pengxh.controller.app.extensions.showCustomDialog
import org.json.JSONException
import org.json.JSONObject
import java.util.concurrent.Executors

class ScanQrCodeActivity : KotlinBaseActivity<ActivityScanQrCodeBinding>() {

    private val kTag = "ScanQrCodeActivity"
    private val cameraExecutor by lazy { Executors.newSingleThreadExecutor() }
    private val scanner by lazy {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }
    private var hasShownResult = false
    private var rawJson: String? = null

    override fun initViewBinding(): ActivityScanQrCodeBinding {
        return ActivityScanQrCodeBinding.inflate(layoutInflater)
    }

    override fun setupTopBarLayout() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, systemBars.top, view.paddingRight, systemBars.bottom)
            insets
        }

        WindowInsetsControllerCompat(window, binding.rootView).isAppearanceLightStatusBars = true
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    override fun initOnCreate(savedInstanceState: Bundle?) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = binding.previewView.surfaceProvider
            }

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            imageAnalyzer.setAnalyzer(cameraExecutor) {
                processImage(it)
            }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this, cameraSelector, preview, imageAnalyzer
                )
            } catch (exc: Exception) {
                Log.e(kTag, "Use case binding failed", exc)
            }

        }, ContextCompat.getMainExecutor(this))
    }

    @OptIn(ExperimentalGetImage::class)
    private fun processImage(imageProxy: ImageProxy) {
        imageProxy.image?.let {
            val image = InputImage.fromMediaImage(it, imageProxy.imageInfo.rotationDegrees)
            scanner.process(image).addOnSuccessListener { codes ->
                if (isDestroyed) return@addOnSuccessListener
                if (codes.isNotEmpty()) {
                    val raw = codes.first().rawValue.toString()
                    rawJson = raw
                    try {
                        renderResult(raw)
                        if (!hasShownResult) {
                            hasShownResult = true
                            binding.resultContainer.visibility = View.VISIBLE
                        }
                    } catch (e: JSONException) {
                        Log.e(kTag, "invalid qr json", e)
                        "二维码格式无效".show(this)
                    }
                }
            }.addOnFailureListener { e ->
                Log.e(kTag, "Barcode scanning failed", e)
            }.addOnCompleteListener {
                imageProxy.close()
            }
        } ?: run {
            imageProxy.close()
        }
    }

    private fun renderResult(rawValue: String) {
        val obj = JSONObject(rawValue)
        binding.resultVersionView.text = "v${obj.optInt("v", 1)}"
        binding.resultRoleView.text = obj.optString("role", "")
        binding.resultDeviceIdView.text = obj.optString("execId", "")
        binding.resultRoomIdView.text = obj.optString("roomId", "")
        binding.resultBrokerView.text = obj.optString("broker", "")
        binding.resultAuthView.text = if (obj.optString("username").isNotEmpty()) {
            "已携带凭据"
        } else {
            "未携带凭据"
        }
    }

    override fun observeRequestState() {

    }

    override fun initEvent() {
        binding.bindDeviceButton.setOnClickListener {
            if (!hasShownResult) {
                "请先扫描二维码".show(this)
                return@setOnClickListener
            }

            showCustomDialog(R.layout.dialog_bind_device, false) { view, dialog ->
                view.findViewById<TextView>(R.id.messageView).text =
                    "将保存受控端 ${binding.resultDeviceIdView.text.takeLast(8)} 的配对凭证，并替换当前已存凭证。"

                view.findViewById<MaterialButton>(R.id.confirmButton).setOnClickListener {
                    val raw = rawJson
                    if (raw.isNullOrBlank()) {
                        dialog.dismiss()
                        "二维码数据已失效，请重新扫描".show(this)
                        return@setOnClickListener
                    }
                    try {
                        val obj = JSONObject(raw)
                        val version = obj.optInt("v", 0)
                        val role = obj.optString("role", "")
                        if (version != 1 || role != "executor") {
                            dialog.dismiss()
                            "不支持的二维码（v=$version, role=$role）".show(this)
                            return@setOnClickListener
                        }
                        getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit().apply {
                            putString(KEY_ROOM_ID, obj.optString("roomId", ""))
                            putString(KEY_PSK, obj.optString("psk", ""))
                            putString(KEY_EXEC_ID, obj.optString("execId", ""))
                            putString(KEY_BROKER, obj.optString("broker", ""))
                            putString(KEY_USERNAME, obj.optString("username", ""))
                            putString(KEY_PASSWORD, obj.optString("password", ""))
                            commit()
                        }
                        dialog.dismiss()
                        setResult(RESULT_OK)
                        finish()
                    } catch (e: JSONException) {
                        Log.e(kTag, "invalid pairing json", e)
                        dialog.dismiss()
                        "二维码解析失败".show(this)
                    }
                }

                view.findViewById<MaterialButton>(R.id.cancelButton).setOnClickListener {
                    dialog.dismiss()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        scanner.close()
    }

    companion object {
        private const val PREF_NAME = "task_controller"
        private const val KEY_ROOM_ID = "roomId"
        private const val KEY_PSK = "psk"
        private const val KEY_EXEC_ID = "execId"
        private const val KEY_BROKER = "broker"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD = "password"
    }
}