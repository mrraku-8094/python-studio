package com.pythonstudio.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Typeface
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.text.InputType
import android.text.Editable
import android.text.TextWatcher
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var editor: EditText
    private lateinit var output: TextView
    private lateinit var tokenInput: EditText
    private lateinit var status: TextView

    private val bridge = "http://127.0.0.1:8766"
    private val prefs by lazy {
        getSharedPreferences("python_studio_private", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 20, 16, 16)
            setBackgroundColor(Color.rgb(20, 22, 30))
        }

        val title = TextView(this).apply {
            text = "Python Studio"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(title)

        status = TextView(this).apply {
            text = "Connecting to Termux..."
            setTextColor(Color.YELLOW)
            textSize = 14f
        }
        root.addView(status)

        tokenInput = EditText(this).apply {
            hint = "Paste private Termux API token once"
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setText(prefs.getString("api_token", "") ?: "")
        }
        root.addView(tokenInput)

        tokenInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                prefs.edit().putString("api_token", s.toString().trim()).apply()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        val checkButton = Button(this).apply {
            text = "Check Connection"
            setOnClickListener { checkConnection() }
        }
        root.addView(checkButton)

        val editorLabel = TextView(this).apply {
            text = "Python Code"
            textSize = 18f
            setTextColor(Color.WHITE)
        }
        root.addView(editorLabel)

        editor = EditText(this).apply {
            setText("print(\"Hello from Python Studio!\")\nprint(10 + 20)")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            minLines = 8
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.rgb(35, 38, 48))
        }
        root.addView(editor, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val runButton = Button(this).apply {
            text = "▶ RUN PYTHON"
            setOnClickListener { runPython() }
        }
        root.addView(runButton)

        val outputLabel = TextView(this).apply {
            text = "Output / AI Reply"
            textSize = 18f
            setTextColor(Color.WHITE)
        }
        root.addView(outputLabel)

        output = TextView(this).apply {
            text = "Python output and AI replies appear here."
            textSize = 14f
            setTextColor(Color.GREEN)
            typeface = Typeface.MONOSPACE
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.rgb(10, 12, 18))
        }
        root.addView(output, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 150
        ))

        val aiButton = Button(this).apply {
            text = "Ask Local AI Assistant"
            setOnClickListener { askAI() }
        }
        root.addView(aiButton)

        setContentView(root)

        // Automatically check the connection when the app opens.
        checkConnection()
    }

    private fun request(path: String, body: JSONObject? = null): JSONObject {
        val connection = URL(bridge + path).openConnection() as HttpURLConnection
        connection.requestMethod = if (body == null) "GET" else "POST"
        connection.connectTimeout = 10000
        connection.readTimeout = 180000
        connection.setRequestProperty(
            "X-API-Token",
            tokenInput.text.toString().trim()
        )

        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }
        }

        val code = connection.responseCode
        val stream = if (code in 200..299)
            connection.inputStream else connection.errorStream

        val response = stream?.bufferedReader()?.use { it.readText() } ?: ""
        connection.disconnect()

        if (code !in 200..299) {
            throw Exception("HTTP $code: $response")
        }

        return JSONObject(response)
    }

    private fun checkConnection() {
        status.text = "Checking Termux and Ollama..."
        thread {
            try {
                val health = request("/health")
                if (health.optString("status") != "online") {
                    throw Exception("Termux bridge is offline")
                }

                val ollama = request(
                    "/api/terminal",
                    JSONObject().put("command", "ollama list")
                )

                runOnUiThread {
                    status.text = if (ollama.optInt("returncode") == 0) {
                        "Connected: Termux + Ollama"
                    } else {
                        "Termux online; check Ollama"
                    }
                    status.setTextColor(Color.GREEN)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "Connection issue: ${e.message}"
                    status.setTextColor(Color.YELLOW)
                }
            }
        }
    }

    private fun runPython() {
        output.text = "Running Python..."
        thread {
            try {
                val body = JSONObject().put("code", editor.text.toString())
                val result = request("/api/run", body)
                val text = result.optString("stdout") +
                    result.optString("stderr") +
                    "\nExit code: " + result.optInt("returncode")

                runOnUiThread { output.text = text }
            } catch (e: Exception) {
                runOnUiThread { output.text = "Error: ${e.message}" }
            }
        }
    }

    private fun askAI() {
        val question = editor.text.toString()
        output.text = "Local AI is thinking..."
        thread {
            try {
                val body = JSONObject().put(
                    "message",
                    "Explain or improve this Python code:\n$question"
                )
                val result = request("/api/chat", body)
                runOnUiThread {
                    output.text = result.optString("reply", result.toString())
                }
            } catch (e: Exception) {
                runOnUiThread { output.text = "AI error: ${e.message}" }
            }
        }
    }
}
