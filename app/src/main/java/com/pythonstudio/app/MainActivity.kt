package com.pythonstudio.app

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.text.InputType
import android.text.Editable
import android.text.TextWatcher
import org.json.JSONObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var editor: EditText
    private lateinit var output: TextView
    private lateinit var status: TextView
    private lateinit var lineNumbers: TextView
    private lateinit var explorer: LinearLayout
    private lateinit var panel: LinearLayout

    private val bg = Color.rgb(30, 30, 30)
    private val panelBg = Color.rgb(37, 37, 38)
    private val accent = Color.rgb(0, 122, 204)
    private val foreground = Color.rgb(220, 220, 220)
    private val prefs by lazy {
        getSharedPreferences("python_studio", MODE_PRIVATE)
    }



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }

        buildWorkspace()
        checkConnection()
    }

    private fun label(text: String, size: Float = 13f, color: Int = foreground): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER_VERTICAL
        }
    }

    private fun button(text: String, action: () -> Unit): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 12f
            setTextColor(this@MainActivity.foreground)
            gravity = Gravity.CENTER
            setPadding(10, 10, 10, 10)
            setBackgroundColor(panelBg)
            setOnClickListener { action() }
        }
    }

    private fun buildWorkspace() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        // Top application bar
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 5, 8, 5)
            setBackgroundColor(Color.rgb(50, 50, 50))
        }

        top.addView(label("‹", 25f), LinearLayout.LayoutParams(35, 45))
        top.addView(label("Python Studio", 16f, Color.WHITE),
            LinearLayout.LayoutParams(0, 45, 1f))
        top.addView(button("⋮") { showSettings() },
            LinearLayout.LayoutParams(45, 45))
        root.addView(top)

        // Editor toolbar
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(5, 3, 5, 3)
            setBackgroundColor(panelBg)
        }

        toolbar.addView(button("☰ Explorer") { toggleExplorer() })
        toolbar.addView(button("▶ Run") { runPython() })
        toolbar.addView(button("AI") { askAI() })
        toolbar.addView(button("Terminal") { showTerminalCommand() })
        root.addView(toolbar)

        // Main workspace
        val workspace = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(bg)
        }

        // Explorer sidebar
        explorer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(7, 8, 5, 5)
            setBackgroundColor(panelBg)
        }

        explorer.addView(label("EXPLORER", 11f))
        explorer.addView(label("OPEN EDITORS", 11f, Color.LTGRAY))
        explorer.addView(button("🐍 main.py") {
            editor.setText(prefs.getString("last_code",
                "print(\"Hello from Python Studio!\")\nprint(10 + 20)") ?: "")
        })
        explorer.addView(label("PROJECT", 11f, Color.LTGRAY))
        explorer.addView(button("📁 workspace") {
            showMessage("Workspace file browsing will be connected to Termux in the next upgrade.")
        })
        explorer.addView(button("📁 projects") {
            showMessage("Project browsing will be connected to Termux in the next upgrade.")
        })
        explorer.addView(button("+ New file") { newFileDialog() })

        workspace.addView(explorer, LinearLayout.LayoutParams(112,
            ViewGroup.LayoutParams.MATCH_PARENT))

        // Editor area
        val editorArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(30, 30, 30))
        }

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.rgb(37, 37, 38))
            gravity = Gravity.CENTER_VERTICAL
        }
        tabs.addView(label("  🐍 main.py   ×", 13f),
            LinearLayout.LayoutParams(0, 42, 1f))
        tabs.addView(button("＋") { newFileDialog() })
        editorArea.addView(tabs)

        val codeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(bg)
        }

        lineNumbers = TextView(this).apply {
            text = "1\n2\n3"
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.GRAY)
            setPadding(7, 12, 7, 12)
            gravity = Gravity.TOP or Gravity.END
            setBackgroundColor(bg)
        }
        codeRow.addView(lineNumbers)

        editor = EditText(this).apply {
            setText(prefs.getString("last_code",
                "print(\"Hello from Python Studio!\")\nprint(10 + 20)") ?: "")
            setTextColor(Color.rgb(220, 220, 220))
            setHintTextColor(Color.GRAY)
            textSize = 14f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setPadding(8, 12, 8, 12)
            setBackgroundColor(bg)
            setHorizontallyScrolling(true)
        }

        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val lines = (s?.toString()?.count { it == '\n' } ?: 0) + 1
                lineNumbers.text = (1..lines).joinToString("\n")
                prefs.edit().putString("last_code", s.toString()).apply()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        codeRow.addView(editor, LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        editorArea.addView(codeRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        workspace.addView(editorArea, LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        root.addView(workspace, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Bottom panel
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(24, 24, 24))
        }

        val panelTabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(panelBg)
        }
        panelTabs.addView(button("OUTPUT") { showPanel("OUTPUT") })
        panelTabs.addView(button("TERMINAL") { showTerminalCommand() })
        panelTabs.addView(button("AI CHAT") { askAI() })
        panel.addView(panelTabs)

        output = TextView(this).apply {
            text = "Ready. Open main.py and press Run."
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.LTGRAY)
            setPadding(10, 8, 10, 8)
            setBackgroundColor(Color.rgb(24, 24, 24))
            gravity = Gravity.TOP or Gravity.START
        }

        panel.addView(ScrollView(this).apply {
            addView(output)
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 125))

        root.addView(panel)

        // Status bar
        status = label("● Connecting to Termux...", 11f, Color.YELLOW)
        status.setPadding(8, 4, 8, 4)
        status.setBackgroundColor(accent)
        root.addView(status)

        setContentView(root)
    }

    private fun checkConnection() {
        status.text = if (Python.isStarted()) {
            "● Embedded Python 3.12 ready"
        } else {
            "● Python engine not started"
        }
        status.setTextColor(
            if (Python.isStarted()) Color.GREEN else Color.YELLOW
        )
    }

    private fun runPython() {
        val code = editor.text.toString()
        output.text = "Running embedded Python..."

        thread {
            try {
                val module = Python.getInstance().getModule("studio_engine")
                val response = module.callAttr("run_code", code)
                val result = JSONObject(response.toString())

                val text = buildString {
                    append(result.optString("stdout"))
                    append(result.optString("stderr"))
                    append("\\n")
                    append(
                        if (result.optBoolean("success"))
                            "Execution completed successfully."
                        else
                            "Execution failed."
                    )
                }

                runOnUiThread { output.text = text }
            } catch (e: Exception) {
                runOnUiThread {
                    output.text = "Python engine error: ${e.message}"
                }
            }
        }
    }

    private fun askAI() {
        showMessage("Offline AI engine is not installed yet. We will add it in the next development stage.")
    }

    private fun showTerminalCommand() {
        val input = EditText(this).apply {
            hint = "Enter Python code"
            setTextColor(Color.BLACK)
            gravity = Gravity.TOP
            minLines = 5
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }

        AlertDialog.Builder(this)
            .setTitle("Python Console")
            .setMessage("Execute Python code using the embedded Python engine.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Run") { _, _ ->
                val code = input.text.toString()
                if (code.isNotBlank()) executeConsoleCode(code)
            }
            .show()
    }

    private fun executeConsoleCode(code: String) {
        output.text = "Running Python console..."
        thread {
            try {
                val module = Python.getInstance().getModule("studio_engine")
                val response = module.callAttr("run_code", code)
                val result = JSONObject(response.toString())

                val text = buildString {
                    append(result.optString("stdout"))
                    append(result.optString("stderr"))
                    append("\\n")
                    append(
                        if (result.optBoolean("success"))
                            "Execution completed successfully."
                        else
                            "Execution failed."
                    )
                }

                runOnUiThread { output.text = text }
            } catch (e: Exception) {
                runOnUiThread {
                    output.text = "Console error: ${e.message}"
                }
            }
        }
    }

    private fun toggleExplorer() {
        explorer.visibility = if (explorer.visibility == View.VISIBLE)
            View.GONE else View.VISIBLE
    }

    private fun showPanel(name: String) {
        output.text = "$name\n\nReady."
    }

    private fun newFileDialog() {
        val input = EditText(this).apply {
            hint = "example.py"
            setSingleLine(true)
            setTextColor(Color.BLACK)
        }
        AlertDialog.Builder(this)
            .setTitle("New editor file")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    editor.setText("# $name\n")
                    output.text = "New editor buffer: $name\nFile saving will be connected to the workspace next."
                }
            }
            .show()
    }

    private fun showSettings() {
        AlertDialog.Builder(this)
            .setTitle("Python Studio")
            .setMessage(
                "Embedded Python: " +
                if (Python.isStarted()) "Ready" else "Not started"
            )
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showMessage(message: String) {
        AlertDialog.Builder(this)
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }
}
