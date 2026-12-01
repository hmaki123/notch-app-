package com.falcon.notch.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.falcon.notch.FalconNotchApp
import com.falcon.notch.data.AppLanguage
import com.falcon.notch.state.IslandActivity
import com.falcon.notch.state.SystemPopupKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ShareToPocketActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = FalconNotchApp.instance
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
            val body = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            val sharedText = when {
                subject.isNotEmpty() && body.isNotEmpty() && !body.contains(subject) -> "$subject — $body"
                body.isNotEmpty() -> body
                else -> subject
            }
            if (sharedText.isNotEmpty()) {
                val appCtx = applicationContext
                app.appScope.launch {
                    val cfg = runCatching { app.settingsRepository.settingsFlow.first() }
                        .getOrDefault(app.stateEngine.settings.value)
                    val isAr = cfg.language == AppLanguage.ARABIC
                    if (!cfg.enablePocket) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                appCtx,
                                if (isAr) "فعّل الجيب الذكي أولاً من Falcon Notch" else "Enable Smart Pocket in Falcon Notch first",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        return@launch
                    }

                    app.pocketRepository.addItem(sharedText, isNote = false)
                    app.stateEngine.postActivity(
                        IslandActivity.SystemPopup(
                            id = "pocket_saved",
                            kind = SystemPopupKind.INFO,
                            title = if (isAr) "تم الحفظ في الجيب" else "Saved to Pocket",
                            subtitle = sharedText.take(24),
                            accentColor = 0xFF38BDF8.toInt()
                        ),
                        autoDismissMs = 2400L,
                        bypassVisibilityFilter = true
                    )
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            appCtx,
                            if (isAr) "تم الحفظ في الجيب الذكي ✓" else "Saved to Falcon Pocket ✓",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
        finish()
    }
}
