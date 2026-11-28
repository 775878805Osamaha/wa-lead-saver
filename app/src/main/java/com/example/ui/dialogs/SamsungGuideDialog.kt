package com.example.ui.dialogs

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.PermissionHelper
import com.example.ui.theme.qaNativePalette
import com.example.ui.theme.QaNativeAppearance

@Composable
fun SamsungGuideDialog(
    onDismiss: () -> Unit
) {
    QaNativeAppearance {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(qaNativePalette.teal.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = qaNativePalette.teal,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = (if (qaNativePalette.light) "دليل Samsung One UI" else "Samsung One UI Guide"),
                        color = qaNativePalette.ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = (if (qaNativePalette.light) "إعدادات التطبيق" else "Keep background detection alive"),
                        color = qaNativePalette.secondary,
                        fontSize = 12.sp
                    )
                }
            }
        },
        text = {
            Column(
                modifier = if (qaNativePalette.light) Modifier.fillMaxWidth().verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth()
            ) {
                Text(
                    text = (if (qaNativePalette.light) "قد تختلف إعدادات البطارية بين إصدارات Samsung. يمكنك مراجعة إعدادات التطبيق من النظام." else "Samsung devices apply strict battery saving rules to background services. To ensure WA Lead Saver captures notifications continuously:"),
                    color = qaNativePalette.secondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                GuideStepItem(
                    stepNumber = "1",
                    title = (if (qaNativePalette.light) "إعدادات البطارية" else "Set Battery to Unrestricted"),
                    instruction = (if (qaNativePalette.light) "الإعدادات ← التطبيقات ← WA Lead Saver ← البطارية. راجع الخيارات المتاحة لجهازك." else "Settings → Apps → WA Lead Saver → Battery → Choose 'Unrestricted'")
                )
                Spacer(modifier = Modifier.height(8.dp))
                GuideStepItem(
                    stepNumber = "2",
                    title = (if (qaNativePalette.light) "التطبيقات في وضع السكون" else "Avoid Deep Sleeping Apps"),
                    instruction = (if (qaNativePalette.light) "راجع حالة التطبيق في إعدادات البطارية. يمكنك تغييرها من النظام إذا رغبت." else "Settings → Battery → Background usage limits → Ensure WA Lead Saver is NEVER in 'Deep sleeping apps' list.")
                )
                Spacer(modifier = Modifier.height(8.dp))
                GuideStepItem(
                    stepNumber = "3",
                    title = (if (qaNativePalette.light) "حالة الخدمة" else "Automatic Self-Healing"),
                    instruction = (if (qaNativePalette.light) "يعتمد اتصال الخدمة على نظام Android والصلاحيات. لا يضمن التطبيق استمرار عملها في جميع الحالات." else "The app's NotificationListenerService automatically reconnects whenever the Android OS restarts or wakes up.")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    PermissionHelper.openAppSettings(context)
                },
                modifier = Modifier.testTag("button_open_samsung_app_settings"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = qaNativePalette.teal)
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = (if (qaNativePalette.light) "فتح إعدادات التطبيق" else "Open App Settings"),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("button_dismiss_samsung_guide")
            ) {
                Text(
                    text = (if (qaNativePalette.light) "إغلاق" else "Got it"),
                    color = qaNativePalette.secondary
                )
            }
        },
        shape = RoundedCornerShape(24.dp),
        containerColor = qaNativePalette.surface
    )
    }
}

@Composable
private fun GuideStepItem(
    stepNumber: String,
    title: String,
    instruction: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(qaNativePalette.teal),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                color = qaNativePalette.ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = instruction,
                color = qaNativePalette.secondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}
