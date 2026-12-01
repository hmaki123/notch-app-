package com.falcon.notch.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.falcon.notch.ui.i18n.LocalStrings
import com.falcon.notch.ui.theme.EditorialDialogSurface
import com.falcon.notch.ui.theme.EditorialOutlinedButton
import com.falcon.notch.ui.theme.EditorialRowDivider
import com.falcon.notch.ui.theme.LocalFalconPalette
import com.falcon.notch.ui.theme.rememberEditorialBuzz
import com.falcon.notch.util.InstalledAppInfo
import com.falcon.notch.util.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppPickerDialog(
    title: String,
    multiSelect: Boolean,
    selectedPackages: Set<String>,
    invertSelectionLabel: Boolean = false,
    helperSubtitle: String? = null,
    onTogglePackage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val p = LocalFalconPalette.current
    val buzz = rememberEditorialBuzz()

    var apps by remember { mutableStateOf<List<InstalledAppInfo>?>(null) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            PermissionUtils.loadInstalledLauncherApps(context)
        }
    }

    // Release static launcher-icon Bitmaps from RAM as soon as the picker dialog closes!
    DisposableEffect(Unit) {
        onDispose {
            PermissionUtils.clearInstalledAppsCache()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        EditorialDialogSurface(cornerRadius = 18.dp) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    color = p.sectionLabel,
                    style = MaterialTheme.typography.titleMedium
                )

                if (!helperSubtitle.isNullOrBlank()) {
                    Text(
                        text = helperSubtitle,
                        color = p.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.searchAppsHint, fontSize = 13.sp, color = p.textSecondary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = p.textSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.border,
                        unfocusedBorderColor = p.borderSubtle,
                        focusedTextColor = p.textPrimary,
                        unfocusedTextColor = p.textPrimary,
                        cursorColor = p.border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                val list = apps
                if (list == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = p.border)
                    }
                } else {
                    val filtered = remember(list, query) {
                        if (query.isBlank()) list
                        else list.filter {
                            it.label.contains(query, ignoreCase = true) ||
                                it.packageName.contains(query, ignoreCase = true)
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.noAppsFound,
                                color = p.textSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            items(filtered, key = { it.packageName }) { app ->
                                val isSelected = if (invertSelectionLabel) {
                                    !selectedPackages.contains(app.packageName)
                                } else {
                                    selectedPackages.contains(app.packageName)
                                }
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                buzz()
                                                onTogglePackage(app.packageName)
                                                if (!multiSelect) onDismiss()
                                            }
                                            .padding(horizontal = 4.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (app.icon != null) {
                                            val img = remember(app.icon) { app.icon.asImageBitmap() }
                                            Image(
                                                bitmap = img,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = app.label,
                                                color = p.textPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = app.packageName,
                                                color = p.textSecondary,
                                                fontSize = 10.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (isSelected) p.border else p.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    EditorialRowDivider()
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    EditorialOutlinedButton(
                        text = strings.closeBtn,
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}
