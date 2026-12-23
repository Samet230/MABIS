package com.zooid.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zooid.app.R
import com.zooid.app.ui.theme.BorderSubtle
import com.zooid.app.ui.theme.MabisCardSurface
import com.zooid.app.ui.theme.MabisGreenPrimary
import com.zooid.app.ui.theme.TextPure
import com.zooid.app.ui.theme.TextSecondary
import com.zooid.app.ui.theme.TextTertiary

/**
 * ZooID (MABIS) - Glassmorphic HUD Giriş Alanı (Bireysel & Kurumsal Form Alanı).
 *
 * Referans tasarım spesifikasyonundaki koyu cam zemin, dairesel sol ikon yuvası,
 * üst etiket ve alt değer yapısını birebir yansıtır.
 */
@Composable
fun MabisGlassInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    isReadOnly: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    var isPasswordVisible by remember { mutableStateOf(false) }

    val activeBorderColor by animateColorAsState(
        targetValue = if (isFocused) MabisGreenPrimary.copy(alpha = 0.85f) else BorderSubtle,
        animationSpec = tween(durationMillis = 180),
        label = "glassFieldBorder"
    )
    val activeIconTint by animateColorAsState(
        targetValue = if (isFocused) MabisGreenPrimary else TextSecondary,
        animationSpec = tween(durationMillis = 180),
        label = "glassFieldIconTint"
    )
    val activeIconBg by animateColorAsState(
        targetValue = if (isFocused) MabisGreenPrimary.copy(alpha = 0.16f) else Color(0x33000000),
        animationSpec = tween(durationMillis = 180),
        label = "glassFieldIconBg"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MabisCardSurface)
            .border(1.1.dp, activeBorderColor, RoundedCornerShape(14.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sol: Dairesel İkon Kutusu
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(activeIconBg)
                    .border(
                        0.8.dp,
                        if (isFocused) MabisGreenPrimary.copy(alpha = 0.4f) else Color(0x22FFFFFF),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = label,
                    tint = activeIconTint,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Orta: Etiket ve Giriş Değeri
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                    letterSpacing = 0.2.sp
                )

                Spacer(modifier = Modifier.height(2.dp))

                if (isReadOnly) {
                    Text(
                        text = if (value.isNotEmpty()) value else placeholder,
                        fontSize = 13.5.sp,
                        color = if (value.isNotEmpty()) TextPure else TextTertiary,
                        fontWeight = if (value.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                } else {
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused },
                        textStyle = TextStyle(
                            color = TextPure,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(MabisGreenPrimary),
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        visualTransformation = if (isPassword && !isPasswordVisible) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                        decorationBox = { innerTextField ->
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    fontSize = 13.sp,
                                    color = TextTertiary
                                )
                            }
                            innerTextField()
                        }
                    )
                }
            }

            // Sağ: Şifre Göz Butonu veya Özel Trailing İkon
            if (isPassword) {
                IconButton(
                    onClick = { isPasswordVisible = !isPasswordVisible },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        painter = painterResource(id = if (isPasswordVisible) R.drawable.ic_ui_eye else R.drawable.ic_ui_eye_off),
                        contentDescription = if (isPasswordVisible) "Şifreyi Gizle" else "Şifreyi Göster",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else if (trailingIcon != null) {
                trailingIcon()
            }
        }
    }
}
