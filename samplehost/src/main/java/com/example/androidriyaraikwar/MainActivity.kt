package com.example.androidriyaraikwar

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.riskchecker.Finding
import com.example.riskchecker.PermissionResult
import com.example.riskchecker.RiskChecker
import com.example.riskchecker.RiskReport
import com.example.riskchecker.Severity
import java.util.concurrent.Executors

/** The only screen. It shows the scan result on top and the permission search below. */
class MainActivity : AppCompatActivity() {

    private lateinit var riskChecker: RiskChecker

    // getAppsByPermissions can be slow, so the search runs on this background thread.
    private val searchExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var scanButton: Button
    private lateinit var scoreText: TextView
    private lateinit var findingsContainer: LinearLayout
    private lateinit var labelsInput: EditText
    private lateinit var searchButton: Button
    private lateinit var messageText: TextView
    private lateinit var appAdapter: AppAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        keepContentAwayFromSystemBars()

        riskChecker = RiskChecker(this)

        scanButton = findViewById(R.id.scanButton)
        scoreText = findViewById(R.id.scoreText)
        findingsContainer = findViewById(R.id.findingsContainer)
        labelsInput = findViewById(R.id.labelsInput)
        searchButton = findViewById(R.id.searchButton)
        messageText = findViewById(R.id.messageText)

        // Tapping an app opens its "App info" screen through the library.
        appAdapter = AppAdapter { app ->
            val opened = riskChecker.openAppSettings(app.packageName)
            if (!opened) {
                Toast.makeText(this, R.string.could_not_open, Toast.LENGTH_SHORT).show()
            }
        }
        val appsList = findViewById<RecyclerView>(R.id.appsList)
        appsList.layoutManager = LinearLayoutManager(this)
        appsList.adapter = appAdapter

        scanButton.setOnClickListener { startScan() }
        searchButton.setOnClickListener { startSearch() }
    }

    override fun onDestroy() {
        super.onDestroy()
        searchExecutor.shutdown()
    }

    // ---------------------------------------------------------------------------------------
    // Scan
    // ---------------------------------------------------------------------------------------

    private fun startScan() {
        scanButton.isEnabled = false
        scoreText.setTextColor(Color.GRAY)
        scoreText.text = getString(R.string.scanning)

        // The library does the work on its own background thread and calls us on the main thread.
        riskChecker.scan { report ->
            if (!isDestroyed) {
                scanButton.isEnabled = true
                showReport(report)
            }
        }
    }

    private fun showReport(report: RiskReport) {
        scoreText.text = getString(R.string.score_format, report.score)
        scoreText.setTextColor(scoreColor(report.score))

        findingsContainer.removeAllViews()
        if (report.findings.isEmpty()) {
            val empty = TextView(this)
            empty.text = getString(R.string.no_findings)
            findingsContainer.addView(empty)
            return
        }
        for (finding in report.findings) {
            findingsContainer.addView(createFindingRow(finding))
        }
    }

    private fun createFindingRow(finding: Finding): View {
        val row = LayoutInflater.from(this)
            .inflate(R.layout.item_finding, findingsContainer, false)
        val color = severityColor(finding.severity)

        row.findViewById<View>(R.id.severityStrip).setBackgroundColor(color)

        val severityText = row.findViewById<TextView>(R.id.findingSeverity)
        severityText.text = finding.severity
        severityText.setTextColor(color)

        row.findViewById<TextView>(R.id.findingTitle).text = finding.title
        row.findViewById<TextView>(R.id.findingDetails).text = finding.details
        return row
    }

    private fun severityColor(severity: String): Int {
        return when (severity) {
            Severity.HIGH -> Color.parseColor("#D32F2F")   // red
            Severity.MEDIUM -> Color.parseColor("#EF6C00") // orange
            else -> Color.parseColor("#1976D2")            // blue
        }
    }

    private fun scoreColor(score: Int): Int {
        return when {
            score >= 80 -> Color.parseColor("#2E7D32") // green
            score >= 50 -> Color.parseColor("#EF6C00") // orange
            else -> Color.parseColor("#D32F2F")        // red
        }
    }

    // ---------------------------------------------------------------------------------------
    // Search
    // ---------------------------------------------------------------------------------------

    private fun startSearch() {
        // "Camera, SMS, Camra" -> ["Camera", "SMS", "Camra"]
        val labels = labelsInput.text.toString()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (labels.isEmpty()) {
            appAdapter.submit(emptyList())
            messageText.text = getString(R.string.empty_search)
            return
        }

        hideKeyboard()
        searchButton.isEnabled = false
        messageText.text = getString(R.string.searching)

        searchExecutor.execute {
            val result = riskChecker.getAppsByPermissions(labels) // background thread
            mainHandler.post {                                    // back to the main thread
                if (!isDestroyed) {
                    searchButton.isEnabled = true
                    showSearchResult(result)
                }
            }
        }
    }

    private fun showSearchResult(result: PermissionResult) {
        appAdapter.submit(result.apps)

        val lines = ArrayList<String>()
        if (result.unknownLabels.isNotEmpty()) {
            lines.add(getString(R.string.not_recognised, result.unknownLabels.joinToString(", ")))
        }
        if (result.apps.isEmpty()) {
            lines.add(getString(R.string.no_apps_found))
        } else {
            lines.add(getString(R.string.apps_found, result.apps.size))
        }
        messageText.text = lines.joinToString("\n")
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(labelsInput.windowToken, 0)
    }

    /**
     * With targetSdk 36 the app draws behind the status and navigation bars (edge-to-edge).
     * This adds padding so our content is not hidden under them or under the keyboard.
     */
    private fun keepContentAwayFromSystemBars() {
        val root = findViewById<View>(R.id.root)
        val basePadding = resources.getDimensionPixelSize(R.dimen.screen_padding)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            view.setPadding(
                basePadding + bars.left,
                basePadding + bars.top,
                basePadding + bars.right,
                basePadding + bars.bottom
            )
            insets
        }
    }
}
