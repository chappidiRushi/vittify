package com.reddy.vittify.presentation.ui.screens.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.theme.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme as VittifyTokens
import com.reddy.vittify.utils.CrashHandler
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CrashActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val logFilePath = intent.getStringExtra(CrashHandler.EXTRA_CRASH_LOG_FILE)
        val inlineCrashLog = intent.getStringExtra(CrashHandler.EXTRA_CRASH_LOG)
            ?: "No crash log available."

        setContent {
            val crashLog by produceState(initialValue = inlineCrashLog, logFilePath) {
                if (!logFilePath.isNullOrBlank()) {
                    value = withContext(Dispatchers.IO) {
                        runCatching { File(logFilePath).readText() }.getOrNull() ?: inlineCrashLog
                    }
                }
            }

            VittifyTheme(darkTheme = isSystemInDarkTheme()) {
                CrashScreen(
                    crashLog = crashLog,
                    onClose = { finishAffinity() },
                    onShare = { shareCrashLog(crashLog) },
                    onCopy = { copyCrashLog(crashLog) }
                )
            }
        }
    }

    private fun copyCrashLog(crashLog: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Vittify Crash Log", crashLog))
        Toast.makeText(this, getString(R.string.logs_copied), Toast.LENGTH_SHORT).show()
    }

    private fun shareCrashLog(crashLog: String) {
        lifecycleScope.launch {
            val shareIntent = withContext(Dispatchers.IO) {
                try {
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val crashFile = File(cacheDir, "vittify_crash_$timestamp.txt")
                    crashFile.writeText(crashLog)
                    val uri = FileProvider.getUriForFile(
                        this@CrashActivity,
                        "$packageName.fileprovider",
                        crashFile
                    )
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Vittify Crash Report")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                } catch (_: Exception) {
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, crashLog)
                        putExtra(Intent.EXTRA_SUBJECT, "Vittify Crash Report")
                    }
                }
            }
            startActivity(Intent.createChooser(shareIntent, "Share crash report"))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrashScreen(
    crashLog: String,
    onClose: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit
) {
    val spacing = VittifyTokens.spacing
    val shapes = VittifyTokens.shapes
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "App Crashed",
                    showBackButton = false,
                    actions = {
                        VittifyIconButton(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.copy_logs),
                            onClick = onCopy
                        )
                        VittifyIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close",
                            onClick = onClose
                        )
                    }
                ),
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.standard, vertical = spacing.compact),
                horizontalArrangement = Arrangement.spacedBy(spacing.hairline)
            ) {
                VittifyButton(
                    text = stringResource(R.string.copy_logs),
                    onClick = onCopy,
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Medium,
                    leadingIcon = Icons.Rounded.ContentCopy,
                    shapeOverride = shapes.splitLeft,
                    modifier = Modifier.weight(1f)
                )
                VittifyButton(
                    text = stringResource(R.string.share),
                    onClick = onShare,
                    variant = VittifyButtonVariant.Primary,
                    size = VittifyButtonSize.Medium,
                    leadingIcon = Icons.Rounded.Share,
                    shapeOverride = shapes.splitRight,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = spacing.standard, vertical = spacing.tight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            VittifyInlineBanner(
                title = "Unexpected Crash",
                message = "Vittify encountered a fatal error and had to stop. Please share the report below to help us fix the issue.",
                tone = VittifyBannerTone.Error,
                icon = Icons.Rounded.Warning
            )

            VittifySectionHeader(title = "Crash Report")

            VittifyPlatter(
                shape = shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Text(
                    text = crashLog,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                )
            }
        }
    }
}
