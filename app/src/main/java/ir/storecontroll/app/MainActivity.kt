package ir.storecontroll.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.IOException
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val adminPassword = "fF@1373"
    private var adapter: BluetoothAdapter? = null
    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var connected = false
    private lateinit var status: TextView
    private lateinit var deviceSpinner: Spinner
    private lateinit var connectButton: Button
    private lateinit var disconnectButton: Button
    private lateinit var openButton: Button
    private lateinit var stopButton: Button
    private lateinit var closeButton: Button
    private lateinit var openLedOn: Button
    private lateinit var openLedOff: Button
    private lateinit var closeLedOn: Button
    private lateinit var closeLedOff: Button
    private lateinit var resetButton: Button
    private var devices: List<BluetoothDevice> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        adapter = BluetoothAdapter.getDefaultAdapter()
        buildUi()
        setControlsEnabled(false)
        if (adapter == null) {
            showStatus("این دستگاه بلوتوث ندارد")
            connectButton.isEnabled = false
        } else {
            requestBluetoothPermission()
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            setBackgroundColor(Color.rgb(18, 25, 38))
        }
        val title = TextView(this).apply {
            text = "STORE CONTROLL"
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, dp(8), 0, dp(16))
        }
        root.addView(title)
        status = TextView(this).apply {
            text = "وضعیت: قطع"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(255, 190, 70))
            setPadding(dp(8), dp(10), dp(8), dp(10))
        }
        root.addView(status)

        val deviceLabel = label("دستگاه بلوتوث جفت‌شده")
        root.addView(deviceLabel)
        deviceSpinner = Spinner(this)
        root.addView(deviceSpinner, LinearLayout.LayoutParams(-1, dp(48)))

        val connectionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        connectButton = button("اتصال", Color.rgb(24, 125, 91))
        disconnectButton = button("قطع اتصال", Color.rgb(95, 105, 120))
        connectionRow.addView(connectButton, weightParams())
        connectionRow.addView(disconnectButton, weightParams())
        root.addView(connectionRow)

        root.addView(section("کنترل کرکره"))
        val shutterRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        openButton = button("OPEN", Color.rgb(24, 125, 91))
        stopButton = button("STOP", Color.rgb(190, 75, 55))
        closeButton = button("CLOSE", Color.rgb(45, 105, 170))
        shutterRow.addView(openButton, weightParams())
        shutterRow.addView(stopButton, weightParams())
        shutterRow.addView(closeButton, weightParams())
        root.addView(shutterRow)

        root.addView(section("چراغ‌ها"))
        openLedOn = button("چراغ باز: روشن", Color.rgb(24, 125, 91))
        openLedOff = button("چراغ باز: خاموش", Color.rgb(75, 85, 100))
        closeLedOn = button("چراغ بسته: روشن", Color.rgb(24, 125, 91))
        closeLedOff = button("چراغ بسته: خاموش", Color.rgb(75, 85, 100))
        root.addView(openLedOn)
        root.addView(openLedOff)
        root.addView(closeLedOn)
        root.addView(closeLedOff)

        root.addView(section("مدیریت"))
        resetButton = button("ریست آردوینو", Color.rgb(135, 85, 35))
        root.addView(resetButton)

        val hint = TextView(this).apply {
            text = "ابتدا HC-05 را از تنظیمات بلوتوث گوشی Pair کنید."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        }
        root.addView(hint)
        setContentView(ScrollView(this).apply { addView(root) })

        connectButton.setOnClickListener { connectSelected() }
        disconnectButton.setOnClickListener { disconnect() }
        openButton.setOnClickListener { send("up") }
        stopButton.setOnClickListener { send("stop") }
        closeButton.setOnClickListener { send("close") }
        openLedOn.setOnClickListener { send("openledon") }
        openLedOff.setOnClickListener { send("openledoff") }
        closeLedOn.setOnClickListener { send("clsledon") }
        closeLedOff.setOnClickListener { send("clsledoff") }
        resetButton.setOnClickListener { confirmAdminAndReset() }
    }

    private fun requestBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 41)
        } else {
            loadPairedDevices()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadPairedDevices()
        } else if (requestCode == 41) {
            showStatus("مجوز بلوتوث داده نشد")
        }
    }

    @Suppress("MissingPermission")
    private fun loadPairedDevices() {
        try {
            val a = adapter ?: return
            if (!a.isEnabled) {
                showStatus("بلوتوث گوشی خاموش است؛ آن را روشن کنید")
                return
            }
            devices = a.bondedDevices?.sortedBy { it.name ?: it.address } ?: emptyList()
            val names = devices.map { "${it.name ?: "Bluetooth"}  (${it.address})" }
            deviceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names.ifEmpty { listOf("هیچ دستگاه Pair شده‌ای نیست") })
            if (devices.isEmpty()) showStatus("ابتدا HC-05 را Pair کنید")
        } catch (e: SecurityException) {
            showStatus("مجوز دسترسی بلوتوث لازم است")
        }
    }

    @Suppress("MissingPermission")
    private fun connectSelected() {
        if (devices.isEmpty()) {
            loadPairedDevices()
            return
        }
        val device = devices.getOrNull(deviceSpinner.selectedItemPosition) ?: return
        showStatus("در حال اتصال به ${device.name ?: device.address} ...")
        connectButton.isEnabled = false
        thread {
            var candidate: BluetoothSocket? = null
            try {
                adapter?.cancelDiscovery()
                candidate = device.createRfcommSocketToServiceRecord(sppUuid)
                candidate.connect()
                socket = candidate
                connected = true
                runOnUiThread {
                    showStatus("متصل به ${device.name ?: "HC-05"}")
                    setControlsEnabled(true)
                    connectButton.isEnabled = true
                }
            } catch (e: Exception) {
                try { candidate?.close() } catch (_: Exception) {}
                connected = false
                runOnUiThread {
                    showStatus("اتصال ناموفق: ${e.message ?: "خطای بلوتوث"}")
                    setControlsEnabled(false)
                    connectButton.isEnabled = true
                }
            }
        }
    }

    private fun send(command: String) {
        thread {
            try {
                val s = socket
                if (!connected || s == null) throw IOException("اتصال برقرار نیست")
                s.outputStream.write((command + "\r\n").toByteArray(Charsets.UTF_8))
                s.outputStream.flush()
                runOnUiThread { showStatus("ارسال شد: $command") }
            } catch (e: Exception) {
                runOnUiThread {
                    showStatus("ارسال ناموفق؛ اتصال را بررسی کنید")
                    setControlsEnabled(false)
                }
            }
        }
    }

    private fun confirmAdminAndReset() {
        val input = EditText(this).apply {
            hint = "رمز مدیریت"
            inputType = 129
        }
        AlertDialog.Builder(this)
            .setTitle("تأیید مدیریت")
            .setMessage("برای ریست آردوینو رمز را وارد کنید.")
            .setView(input)
            .setNegativeButton("انصراف", null)
            .setPositiveButton("تأیید") { _, _ ->
                if (input.text.toString() == adminPassword) {
                    send("RESET")
                } else {
                    showStatus("رمز مدیریت اشتباه است")
                }
            }.show()
    }

    private fun disconnect() {
        connected = false
        thread {
            try { socket?.close() } catch (_: Exception) {}
            socket = null
            runOnUiThread {
                setControlsEnabled(false)
                showStatus("اتصال قطع شد")
            }
        }
    }

    private fun setControlsEnabled(enabled: Boolean) {
        listOf(openButton, stopButton, closeButton, openLedOn, openLedOff,
            closeLedOn, closeLedOff, resetButton, disconnectButton).forEach { it.isEnabled = enabled }
        connectButton.isEnabled = !enabled
    }

    private fun showStatus(message: String) {
        status.text = "وضعیت: $message"
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(Color.WHITE)
        setPadding(0, dp(12), 0, dp(4))
    }

    private fun section(text: String) = TextView(this).apply {
        this.text = text
        textSize = 18f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.rgb(110, 190, 255))
        setPadding(0, dp(18), 0, dp(8))
    }

    private fun button(text: String, color: Int) = Button(this).apply {
        this.text = text
        textSize = 13f
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(color))
        layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply {
            setMargins(dp(3), dp(4), dp(3), dp(4))
        }
    }

    private fun weightParams() = LinearLayout.LayoutParams(0, dp(52), 1f).apply {
        setMargins(dp(2), dp(3), dp(2), dp(3))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }
}
