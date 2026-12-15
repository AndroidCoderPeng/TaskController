package com.pengxh.controller.app.view

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pengxh.controller.app.R
import com.pengxh.controller.app.base.KotlinBaseActivity
import com.pengxh.controller.app.databinding.ActivityMainBinding
import com.pengxh.controller.app.extensions.show
import com.pengxh.controller.app.utils.Constant
import com.pengxh.controller.app.utils.CustomWorkdayManager
import pub.devrel.easypermissions.EasyPermissions
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class MainActivity : KotlinBaseActivity<ActivityMainBinding>(),
    EasyPermissions.PermissionCallbacks {

    private val kTag = "MainActivity"
    private val permissionsCode = 10001
    private val qrcodeContract by lazy { ActivityResultContracts.StartActivityForResult() }

    override fun initViewBinding(): ActivityMainBinding {
        return ActivityMainBinding.inflate(layoutInflater)
    }

    override fun setupTopBarLayout() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT

        ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, systemBars.top, view.paddingRight, 0)
            insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.recyclerView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, 0, view.paddingRight, systemBars.bottom)
            insets
        }

        WindowInsetsControllerCompat(window, binding.rootView).isAppearanceLightStatusBars = true

        // 绑定之后数据同步再刷新标题
        updateToolbarTitle("")
    }

    private fun updateToolbarTitle(dayFlag: String?) {
        val today = LocalDate.now(ZoneId.of(Constant.CHINA_ZONE_ID))
        val text = if (dayFlag.isNullOrBlank()) {
            String.format(
                Locale.CHINA, "%04d年%02d月%02d日 %s",
                today.year,
                today.monthValue,
                today.dayOfMonth, CustomWorkdayManager.getDayLabel(today.dayOfWeek)
            )
        } else {
            String.format(
                Locale.CHINA, "%04d年%02d月%02d日 %s（%s）",
                today.year,
                today.monthValue,
                today.dayOfMonth, CustomWorkdayManager.getDayLabel(today.dayOfWeek), dayFlag
            )
        }
        binding.toolbar.title = text
    }

    /**
     * 构建用户权限列表
     * 先添加通用权限，再根据Android版本添加特定权限
     */
    private fun buildUserPermissions(): Array<String> {
        val commonPermissions = arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.CAMERA
        )

        val additionalPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            emptyList<String>()
        } else {
            // Android 12以下使用传统蓝牙权限
            emptyList<String>()
        }
        return commonPermissions + additionalPermissions
    }

    override fun initOnCreate(savedInstanceState: Bundle?) {
        val permissions = buildUserPermissions()
        if (!EasyPermissions.hasPermissions(this, *permissions)) {
            EasyPermissions.requestPermissions(
                this,
                "${resources.getString(R.string.app_name)}需要获取必要权限",
                permissionsCode,
                *permissions
            )
        }
    }

    override fun observeRequestState() {

    }

    override fun initEvent() {
        binding.scanDeviceButton.setOnClickListener {
            Intent(this, ScanQrCodeActivity::class.java).apply {
                qrcodeLauncher.launch(this)
            }
        }
    }

    private val qrcodeLauncher = registerForActivityResult(qrcodeContract) { result ->
        if (result.resultCode == RESULT_OK) {
            val content = result.data?.getStringExtra("content")
            if (content.isNullOrBlank()) {
                "二维码识别失败".show(this)
                return@registerForActivityResult
            }

            // content: {"v":1,"roomId":"253cfda8cea8e38da80d7cb4f4712ff8","psk":"7a04ed63321fc88f0f20c9f254c462ef9419ed1dc1e316dea2003814b01d390c","execId":"20a917dbc327a12ca2ce0cbe93d814dc","role":"executor","broker":"ssl://broker.emqx.io:8883"}
            Log.d(kTag, "content: $content")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        EasyPermissions.onRequestPermissionsResult(requestCode, permissions, grantResults, this)
    }

    override fun onPermissionsGranted(requestCode: Int, perms: MutableList<String>) {

    }

    override fun onPermissionsDenied(requestCode: Int, perms: MutableList<String>) {
//        AlertMessageDialog.Builder()
//            .setContext(this)
//            .setTitle("提示")
//            .setMessage("请手动授予\n${perms.joinToString("\n")}\n权限或者重启应用获取权限")
//            .setPositiveButton("确定")
//            .setOnDialogButtonClickListener(object :
//                AlertMessageDialog.OnDialogButtonClickListener {
//                override fun onConfirmClick() {
//                    finish()
//                }
//            }).build().show()
    }
}