package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PhoneAuthRegistry
import com.example.ui.icons.MarkEmailRead
import com.example.ui.icons.Visibility
import com.example.ui.icons.VisibilityOff
import com.example.ui.theme.ExpressRed

@Composable
fun LoginScreen(
    isLoading: Boolean = false,
    onLoginClick: (
        phone: String,
        pass: String,
        onNeedsEmailVerification: (String) -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onNavigateSignUp: () -> Unit,
    onNavigateVerifyEmail: (String) -> Unit = {},
    onForgotPasswordClick: ((String, (String) -> Unit, (String) -> Unit) -> Unit)? = null
) {
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPhoneMode by remember { mutableStateOf(true) }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var forgotPhoneInput by remember { mutableStateOf("") }
    var forgotSuccessMsg by remember { mutableStateOf<String?>(null) }
    var unverifiedEmailPrompt by remember { mutableStateOf<String?>(null) }

    val cs = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()

    val backgroundBrush = remember(cs.background, cs.surfaceVariant) {
        Brush.verticalGradient(
            colors = listOf(
                cs.background,
                cs.background,
                cs.surfaceVariant.copy(alpha = 0.35f)
            )
        )
    }

    val phoneTabBg by animateColorAsState(
        targetValue = if (isPhoneMode) ExpressRed else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "phone_tab_bg"
    )
    val emailTabBg by animateColorAsState(
        targetValue = if (!isPhoneMode) ExpressRed else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "email_tab_bg"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .verticalScroll(scrollState)
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(
                modifier = Modifier.windowInsetsTopHeight(
                    WindowInsets.statusBars.union(WindowInsets.displayCutout)
                )
            )
            Spacer(modifier = Modifier.height(28.dp))

            // Centered Brand Header (Official Logo Only — No Banner)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    modifier = Modifier
                        .size(84.dp)
                        .testTag("login_official_logo"),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black,
                    border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.75f)),
                    shadowElevation = 8.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_logo),
                        contentDescription = "شعار البطل إكسبريس كابتن",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "البطل إكسبريس كابتن",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 23.sp,
                        letterSpacing = 0.2.sp
                    ),
                    color = cs.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "أهلاً بك مجدداً، سجل دخولك للمتابعة.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    ),
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Main Login Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.65f)),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                ) {
                    // Clear Section Title
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(22.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(ExpressRed)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "تسجيل دخول الكابتن",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp
                            ),
                            color = cs.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Login Mode Toggle: Phone Number vs Email
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.background)
                            .border(
                                width = 1.dp,
                                color = cs.outline.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(phoneTabBg)
                                .clickable {
                                    isPhoneMode = true
                                    errorMessage = null
                                }
                                .testTag("login_mode_phone_tab"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = if (isPhoneMode) Color.White else cs.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "برقم الهاتف",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isPhoneMode) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.5.sp
                                    ),
                                    color = if (isPhoneMode) Color.White else cs.onSurfaceVariant
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(emailTabBg)
                                .clickable {
                                    isPhoneMode = false
                                    errorMessage = null
                                }
                                .testTag("login_mode_email_tab"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = null,
                                    tint = if (!isPhoneMode) Color.White else cs.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "بالبريد الإلكتروني",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (!isPhoneMode) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.5.sp
                                    ),
                                    color = if (!isPhoneMode) Color.White else cs.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Phone or Email Input
                    Text(
                        text = if (isPhoneMode) "رقم الهاتف المسجل" else "البريد الإلكتروني المسجل",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        ),
                        color = cs.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { raw ->
                            phone = if (isPhoneMode && !raw.contains("@")) {
                                PhoneAuthRegistry.cleanInvisibleChars(raw)
                            } else {
                                raw
                            }
                            if (raw.contains("@") && isPhoneMode) {
                                isPhoneMode = false
                            }
                            errorMessage = null
                        },
                        placeholder = {
                            Text(
                                text = if (isPhoneMode) "مثال: 01012345678" else "captain@example.com",
                                color = cs.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (!isPhoneMode || phone.contains("@")) {
                                    Icons.Default.Email
                                } else {
                                    Icons.Default.Phone
                                },
                                contentDescription = null,
                                tint = cs.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isPhoneMode && !phone.contains("@")) {
                                KeyboardType.Phone
                            } else {
                                KeyboardType.Email
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ExpressRed,
                            unfocusedBorderColor = cs.outline.copy(alpha = 0.7f),
                            focusedContainerColor = cs.surfaceVariant.copy(alpha = 0.65f),
                            unfocusedContainerColor = cs.background.copy(alpha = 0.85f),
                            focusedTextColor = cs.onSurface,
                            unfocusedTextColor = cs.onSurface,
                            cursorColor = ExpressRed
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_phone_input")
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Password Input
                    Text(
                        text = "كلمة السر",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        ),
                        color = cs.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        placeholder = {
                            Text(
                                text = "أدخل كلمة السر",
                                color = cs.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = cs.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) {
                                        Icons.Default.Visibility
                                    } else {
                                        Icons.Default.VisibilityOff
                                    },
                                    contentDescription = "عرض كلمة السر",
                                    tint = if (isPasswordVisible) cs.secondary else cs.onSurfaceVariant
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (isPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ExpressRed,
                            unfocusedBorderColor = cs.outline.copy(alpha = 0.7f),
                            focusedContainerColor = cs.surfaceVariant.copy(alpha = 0.65f),
                            unfocusedContainerColor = cs.background.copy(alpha = 0.85f),
                            focusedTextColor = cs.onSurface,
                            unfocusedTextColor = cs.onSurface,
                            cursorColor = ExpressRed
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_password_input")
                    )

                    // Inline Error Message Banner
                    AnimatedVisibility(
                        visible = !errorMessage.isNullOrBlank(),
                        enter = fadeIn(animationSpec = tween(180)),
                        exit = fadeOut(animationSpec = tween(150))
                    ) {
                        errorMessage?.let { err ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = ExpressRed.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, ExpressRed.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = err,
                                    color = ExpressRed,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 20.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    // Forgot Password Link
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        TextButton(
                            onClick = {
                                forgotPhoneInput = phone
                                forgotSuccessMsg = null
                                showForgotPasswordDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("login_forgot_password_button")
                        ) {
                            Text(
                                text = "نسيت كلمة السر؟",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = cs.secondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Prominent Red Login Button
                    Button(
                        onClick = {
                            onLoginClick(
                                PhoneAuthRegistry.cleanInvisibleChars(phone),
                                password,
                                { unverifiedEmail ->
                                    unverifiedEmailPrompt = unverifiedEmail
                                },
                                { err ->
                                    errorMessage = err
                                }
                            )
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ExpressRed,
                            contentColor = Color.White,
                            disabledContainerColor = ExpressRed.copy(alpha = 0.55f),
                            disabledContentColor = Color.White.copy(alpha = 0.85f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 4.dp,
                            pressedElevation = 1.dp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("login_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "جاري تسجيل الدخول...",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            )
                        } else {
                            Text(
                                text = if (isPhoneMode) "دخول برقم الهاتف" else "تسجيل الدخول",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Sign Up Navigation Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ليس لديك حساب كابتن؟",
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
                )
                TextButton(
                    onClick = onNavigateSignUp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("login_signup_button")
                ) {
                    Text(
                        text = "إنشاء حساب جديد",
                        color = cs.secondary,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }

        // Forgot Password Dialog
        if (showForgotPasswordDialog) {
            AlertDialog(
                onDismissRequest = { showForgotPasswordDialog = false },
                title = {
                    Text(
                        text = "استعادة كلمة السر",
                        style = MaterialTheme.typography.titleLarge,
                        color = ExpressRed,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "أدخل البريد الإلكتروني أو رقم الهاتف المرتبط بحسابك لاستعادة كلمة السر:",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = forgotPhoneInput,
                            onValueChange = { forgotPhoneInput = it },
                            placeholder = {
                                Text("example@email.com أو 010XXXXXXXX", color = cs.onSurfaceVariant)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ExpressRed,
                                unfocusedBorderColor = cs.outline,
                                focusedContainerColor = cs.surfaceVariant.copy(alpha = 0.65f),
                                unfocusedContainerColor = cs.background.copy(alpha = 0.85f),
                                focusedTextColor = cs.onSurface,
                                unfocusedTextColor = cs.onSurface,
                                cursorColor = ExpressRed
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        forgotSuccessMsg?.let { msg ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = msg,
                                color = cs.secondary,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (forgotPhoneInput.isNotBlank()) {
                                if (onForgotPasswordClick != null) {
                                    onForgotPasswordClick(
                                        forgotPhoneInput.trim(),
                                        { success -> forgotSuccessMsg = success },
                                        { error -> forgotSuccessMsg = error }
                                    )
                                } else {
                                    forgotSuccessMsg = if (forgotPhoneInput.contains("@")) {
                                        "تم إرسال رابط إعادة تعيين كلمة السر إلى بريدك الإلكتروني بنجاح."
                                    } else {
                                        "تم إرسال رمز استعادة كلمة السر إلى $forgotPhoneInput"
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ExpressRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إرسال الرابط / الرمز")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showForgotPasswordDialog = false }) {
                        Text("إلغاء", color = cs.onSurfaceVariant)
                    }
                },
                containerColor = cs.surface,
                shape = RoundedCornerShape(20.dp)
            )
        }

        // Unverified Email Dialog
        unverifiedEmailPrompt?.let { unverifiedEmail ->
            AlertDialog(
                onDismissRequest = { unverifiedEmailPrompt = null },
                icon = {
                    Icon(
                        imageVector = Icons.Default.MarkEmailRead,
                        contentDescription = null,
                        tint = cs.secondary,
                        modifier = Modifier.size(36.dp)
                    )
                },
                title = {
                    Text(
                        text = "تأكيد البريد الإلكتروني مطلوب",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "حسابك ككابتن لم يتم تفعيله بعد، حيث يلزم تأكيد البريد الإلكتروني أولاً لتتمكن من استقبال الطلبات.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "البريد المسجل: $unverifiedEmail",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = cs.secondary
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val emailToPass = unverifiedEmailPrompt ?: ""
                            unverifiedEmailPrompt = null
                            onNavigateVerifyEmail(emailToPass)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ExpressRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("تأكيد الحساب الآن")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { unverifiedEmailPrompt = null }) {
                        Text("إلغاء", color = cs.onSurfaceVariant)
                    }
                },
                containerColor = cs.surface,
                shape = RoundedCornerShape(20.dp)
            )
        }
    }
}
