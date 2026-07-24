package com.example.remotemouse

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private var client: NetworkClient? = null
    private var gyroMouse: GyroMouse? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etIp = findViewById<EditText>(R.id.etIp)
        val etPort = findViewById<EditText>(R.id.etPort)
        val btnConnect = findViewById<Button>(R.id.btnConnect)
        val btnAutoFind = findViewById<Button>(R.id.btnAutoFind)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val statusDot = findViewById<android.view.View>(R.id.statusDot)
        val touchpad = findViewById<FrameLayout>(R.id.touchpad)

        val btnLeftClick = findViewById<Button>(R.id.btnLeftClick)
        val btnRightClick = findViewById<Button>(R.id.btnRightClick)
        val btnScrollUp = findViewById<Button>(R.id.btnScrollUp)
        val btnScrollDown = findViewById<Button>(R.id.btnScrollDown)

        val switchGyro = findViewById<Switch>(R.id.switchGyro)

        val etKeyboard = findViewById<EditText>(R.id.etKeyboard)
        val btnSendText = findViewById<Button>(R.id.btnSendText)
        val btnKeyEnter = findViewById<Button>(R.id.btnKeyEnter)
        val btnKeyBackspace = findViewById<Button>(R.id.btnKeyBackspace)
        val btnKeySpace = findViewById<Button>(R.id.btnKeySpace)

        val btnHkCopy = findViewById<Button>(R.id.btnHkCopy)
        val btnHkPaste = findViewById<Button>(R.id.btnHkPaste)
        val btnHkCut = findViewById<Button>(R.id.btnHkCut)
        val btnHkUndo = findViewById<Button>(R.id.btnHkUndo)
        val btnHkRedo = findViewById<Button>(R.id.btnHkRedo)
        val btnHkSave = findViewById<Button>(R.id.btnHkSave)
        val btnHkAltTab = findViewById<Button>(R.id.btnHkAltTab)
        val btnHkWinD = findViewById<Button>(R.id.btnHkWinD)
        val btnHkAltF4 = findViewById<Button>(R.id.btnHkAltF4)

        val btnClipboardGet = findViewById<Button>(R.id.btnClipboardGet)
        val btnClipboardSend = findViewById<Button>(R.id.btnClipboardSend)

        val btnShowApps = findViewById<Button>(R.id.btnShowApps)

        val btnMediaPrev = findViewById<Button>(R.id.btnMediaPrev)
        val btnMediaPlayPause = findViewById<Button>(R.id.btnMediaPlayPause)
        val btnMediaNext = findViewById<Button>(R.id.btnMediaNext)
        val btnVolDown = findViewById<Button>(R.id.btnVolDown)
        val btnMute = findViewById<Button>(R.id.btnMute)
        val btnVolUp = findViewById<Button>(R.id.btnVolUp)

        val btnSleep = findViewById<Button>(R.id.btnSleep)
        val btnRestart = findViewById<Button>(R.id.btnRestart)
        val btnShutdown = findViewById<Button>(R.id.btnShutdown)

        gyroMouse = GyroMouse(this) { client }

        fun setStatusColor(colorRes: Int) {
            (statusDot.background as? GradientDrawable)?.setColor(
                resources.getColor(colorRes, theme)
            )
        }

        fun connectTo(ip: String, port: Int) {
            client?.stop()
            val newClient = NetworkClient(ip, port)
            newClient.onConnected = {
                runOnUiThread {
                    tvStatus.text = "ПОДКЛЮЧЕНО: $ip:$port"
                    setStatusColor(R.color.status_online)
                }
            }
            newClient.onError = { msg ->
                runOnUiThread {
                    tvStatus.text = "ОШИБКА: $msg"
                    setStatusColor(R.color.status_offline)
                }
            }
            newClient.onClipboard = { text ->
                runOnUiThread {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("remote_mouse", text))
                    Toast.makeText(this, "Скопировано с ПК в буфер телефона", Toast.LENGTH_SHORT).show()
                }
            }
            newClient.onApps = { titles ->
                runOnUiThread { showAppsDialog(titles, newClient) }
            }
            newClient.start()
            client = newClient
            tvStatus.text = "ПОДКЛЮЧЕНИЕ..."
        }

        btnAutoFind.setOnClickListener {
            tvStatus.text = "ПОИСК ПК В СЕТИ..."
            thread {
                val found = Discovery.discover(3000)
                runOnUiThread {
                    if (found != null) {
                        etIp.setText(found.ip)
                        etPort.setText(found.port.toString())
                        connectTo(found.ip, found.port)
                    } else {
                        tvStatus.text = "НЕ НАЙДЕН. Проверь сервер и Wi-Fi, либо введи IP вручную"
                        setStatusColor(R.color.status_offline)
                    }
                }
            }
        }

        btnConnect.setOnClickListener {
            val ip = etIp.text.toString().trim()
            val port = etPort.text.toString().trim().toIntOrNull() ?: 5555
            if (ip.isEmpty()) {
                Toast.makeText(this, "Введи IP или нажми «Найти ПК автоматически»", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            connectTo(ip, port)
        }

        // Автоподключение при старте приложения
        thread {
            val found = Discovery.discover(2500)
            if (found != null) {
                runOnUiThread {
                    etIp.setText(found.ip)
                    etPort.setText(found.port.toString())
                }
                connectTo(found.ip, found.port)
            }
        }

        // Тачпад (мультитач: 1 палец - курсор, 2 пальца - скролл/зум)
        touchpad.setOnTouchListener(TouchpadGestures({ client }))

        btnLeftClick.setOnClickListener { client?.clickLeft() }
        btnRightClick.setOnClickListener { client?.clickRight() }
        btnScrollUp.setOnClickListener { client?.scroll(5) }
        btnScrollDown.setOnClickListener { client?.scroll(-5) }

        // Gyro-mouse
        switchGyro.setOnCheckedChangeListener { _, isChecked ->
            val gyro = gyroMouse
            if (gyro == null || !gyro.isAvailable) {
                Toast.makeText(this, "На этом телефоне нет гироскопа", Toast.LENGTH_SHORT).show()
                switchGyro.isChecked = false
                return@setOnCheckedChangeListener
            }
            if (isChecked) {
                gyro.start()
                Toast.makeText(this, "Gyro-mouse включен — наклоняй телефон", Toast.LENGTH_SHORT).show()
            } else {
                gyro.stop()
            }
        }

        // Клавиатура
        btnSendText.setOnClickListener {
            val text = etKeyboard.text.toString()
            if (text.isNotEmpty()) {
                client?.typeText(text)
                etKeyboard.setText("")
            }
        }
        btnKeyEnter.setOnClickListener { client?.pressKey("enter") }
        btnKeyBackspace.setOnClickListener { client?.pressKey("backspace") }
        btnKeySpace.setOnClickListener { client?.pressKey("space") }

        // Горячие клавиши
        btnHkCopy.setOnClickListener { client?.hotkey("copy") }
        btnHkPaste.setOnClickListener { client?.hotkey("paste") }
        btnHkCut.setOnClickListener { client?.hotkey("cut") }
        btnHkUndo.setOnClickListener { client?.hotkey("undo") }
        btnHkRedo.setOnClickListener { client?.hotkey("redo") }
        btnHkSave.setOnClickListener { client?.hotkey("save") }
        btnHkAltTab.setOnClickListener { client?.hotkey("alttab") }
        btnHkWinD.setOnClickListener { client?.hotkey("showdesktop") }
        btnHkAltF4.setOnClickListener { client?.hotkey("altf4") }

        // Буфер обмена
        btnClipboardGet.setOnClickListener {
            client?.requestClipboard()
                ?: Toast.makeText(this, "Сначала подключись к ПК", Toast.LENGTH_SHORT).show()
        }
        btnClipboardSend.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
            if (text.isNullOrEmpty()) {
                Toast.makeText(this, "В буфере телефона пусто", Toast.LENGTH_SHORT).show()
            } else {
                client?.sendClipboard(text)
                Toast.makeText(this, "Отправлено на ПК", Toast.LENGTH_SHORT).show()
            }
        }

        // Список приложений
        btnShowApps.setOnClickListener {
            if (client == null) {
                Toast.makeText(this, "Сначала подключись к ПК", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Загружаю список окон...", Toast.LENGTH_SHORT).show()
                client?.requestApps()
            }
        }

        // Медиа
        btnMediaPrev.setOnClickListener { client?.media("PREV") }
        btnMediaPlayPause.setOnClickListener { client?.media("PLAYPAUSE") }
        btnMediaNext.setOnClickListener { client?.media("NEXT") }
        btnVolDown.setOnClickListener { client?.media("VOLDOWN") }
        btnMute.setOnClickListener { client?.media("MUTE") }
        btnVolUp.setOnClickListener { client?.media("VOLUP") }

        // Питание
        fun confirmPower(title: String, action: String) {
            AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage("Точно выполнить это действие на ПК?")
                .setPositiveButton("Да") { _, _ -> client?.power(action) }
                .setNegativeButton("Отмена", null)
                .show()
        }
        btnSleep.setOnClickListener { confirmPower("Сон", "SLEEP") }
        btnRestart.setOnClickListener { confirmPower("Перезагрузка", "RESTART") }
        btnShutdown.setOnClickListener { confirmPower("Выключение", "SHUTDOWN") }
    }

    private fun showAppsDialog(titles: List<String>, netClient: NetworkClient) {
        if (titles.isEmpty()) {
            Toast.makeText(this, "Не удалось получить список окон", Toast.LENGTH_SHORT).show()
            return
        }
        val items = titles.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Активные окна на ПК")
            .setItems(items) { _, which ->
                netClient.focusApp(items[which])
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        gyroMouse?.stop()
        client?.stop()
    }
}
