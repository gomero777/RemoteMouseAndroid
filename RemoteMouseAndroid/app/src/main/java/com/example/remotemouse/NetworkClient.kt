package com.example.remotemouse

import android.util.Base64
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.thread

/**
 * Держит одно TCP-соединение с ПК-сервером. Команды уходят из очереди в отдельном
 * потоке, ответы сервера (буфер обмена, список окон) читаются в другом потоке
 * и раздаются через колбэки onClipboard / onApps.
 */
class NetworkClient(private val host: String, private val port: Int) {

    private val queue = LinkedBlockingQueue<String>()
    @Volatile private var running = false
    @Volatile var connected = false
        private set

    var onError: ((String) -> Unit)? = null
    var onConnected: (() -> Unit)? = null
    var onClipboard: ((String) -> Unit)? = null
    var onApps: ((List<String>) -> Unit)? = null

    fun start() {
        if (running) return
        running = true
        thread(isDaemon = true) {
            try {
                Socket(host, port).use { socket ->
                    val out: OutputStream = socket.getOutputStream()
                    connected = true
                    onConnected?.invoke()

                    // Поток чтения ответов сервера
                    thread(isDaemon = true) {
                        try {
                            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                            while (running) {
                                val line = reader.readLine() ?: break
                                handleIncoming(line)
                            }
                        } catch (_: Exception) {
                        }
                    }

                    while (running) {
                        val cmd = queue.take()
                        out.write((cmd + "\n").toByteArray())
                        out.flush()
                    }
                }
            } catch (e: Exception) {
                connected = false
                onError?.invoke(e.message ?: "Ошибка подключения")
            }
        }
    }

    private fun handleIncoming(line: String) {
        when {
            line.startsWith("CLIPBOARDB64:") -> {
                val b64 = line.removePrefix("CLIPBOARDB64:")
                val text = try {
                    String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
                } catch (e: Exception) {
                    ""
                }
                onClipboard?.invoke(text)
            }
            line.startsWith("APPSB64:") -> {
                val b64 = line.removePrefix("APPSB64:")
                val joined = try {
                    String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
                } catch (e: Exception) {
                    ""
                }
                val titles = joined.split("\n").filter { it.isNotBlank() }
                onApps?.invoke(titles)
            }
        }
    }

    fun send(command: String) {
        if (running) queue.offer(command)
    }

    fun stop() {
        running = false
        connected = false
    }

    // --- Мышь ---
    fun move(dx: Float, dy: Float) = send("MOVE $dx $dy")
    fun clickLeft() = send("CLICK LEFT")
    fun clickRight() = send("CLICK RIGHT")
    fun doubleClick() = send("DOUBLECLICK")
    fun scroll(dy: Int) = send("SCROLL $dy")
    fun zoom(amount: Int) = send("ZOOM $amount")
    fun mouseDown() = send("DOWN LEFT")
    fun mouseUp() = send("UP LEFT")

    // --- Клавиатура ---
    fun typeText(text: String) = send("TEXT $text")
    fun pressKey(key: String) = send("KEY $key")
    fun hotkey(name: String) = send("HOTKEY $name")

    // --- Медиа ---
    fun media(action: String) = send("MEDIA $action")

    // --- Питание ---
    fun power(action: String) = send("POWER $action")

    // --- Буфер обмена ---
    fun requestClipboard() = send("CLIPBOARD_GET")
    fun sendClipboard(text: String) {
        val b64 = Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        send("CLIPBOARD_SET $b64")
    }

    // --- Приложения ---
    fun requestApps() = send("LISTAPPS")
    fun focusApp(title: String) = send("FOCUSAPP $title")
}
