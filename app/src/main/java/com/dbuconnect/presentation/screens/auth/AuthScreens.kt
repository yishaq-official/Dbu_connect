package com.dbuconnect.presentation.screens.auth

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.dbuconnect.presentation.components.GoogleButton
import com.dbuconnect.presentation.components.PrimaryButton
import com.dbuconnect.presentation.screens.onboarding.DBULogo
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.AuthViewModel
import com.dbuconnect.presentation.viewmodels.EmailRules
import com.dbuconnect.presentation.viewmodels.MIN_PASSWORD_LENGTH

@Composable
fun LoginScreen(
    onLoginSuccess: (isProfileComplete: Boolean) -> Unit,
    onNavigateToSignUp: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    var passwordVisible by remember { mutableStateOf(false) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.isLoggedIn, state.user?.isProfileComplete) {
        val user = state.user
        if (state.isLoggedIn && user != null) {
            onLoginSuccess(user.isProfileComplete)
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(state.error) {
        state.error?.let {
            if (it.startsWith("SUCCESS:")) {
                android.widget.Toast.makeText(context, it.substringAfter("SUCCESS:").trim(), android.widget.Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundWhite)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Login and Security",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))

        DBULogo(modifier = Modifier.align(Alignment.CenterHorizontally))

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Welcome back!",
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Sign in with your email to continue.",
            fontSize = 16.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
            lineHeight = 24.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Account Email
        Text(
            text = "Email Address",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = state.email,
            onValueChange = { viewModel.updateEmail(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("name@gmail.com", color = TextTertiary) },
            leadingIcon = {
                Icon(Icons.Outlined.Email, contentDescription = null, tint = TextSecondary)
            },
            isError = state.emailError != null,
            supportingText = state.emailError?.let { { Text(it, color = StatusError) } },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PrimaryGreen,
                unfocusedBorderColor = BorderDefault,
                focusedContainerColor = BackgroundWhite,
                unfocusedContainerColor = BackgroundWhite
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Password
        Text(
            text = "Password",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = state.password,
            onValueChange = { viewModel.updatePassword(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("••••••••", color = TextTertiary) },
            leadingIcon = {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextSecondary)
            },
            isError = state.passwordError != null,
            supportingText = state.passwordError?.let { { Text(it, color = StatusError) } },
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        if (passwordVisible) Icons.Outlined.Visibility
                        else Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None
            else PasswordVisualTransformation(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PrimaryGreen,
                unfocusedBorderColor = BorderDefault,
                focusedContainerColor = BackgroundWhite,
                unfocusedContainerColor = BackgroundWhite
            ),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = "Forgot Password?",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryGreen,
                modifier = Modifier
                    .clickable { 
                        viewModel.clearError()
                        showForgotPasswordDialog = true 
                    }
                    .padding(vertical = 4.dp)
            )
        }

        if (showForgotPasswordDialog) {
            AlertDialog(
                onDismissRequest = { 
                    viewModel.clearError()
                    showForgotPasswordDialog = false 
                },
                title = {
                    Text(
                        text = "Reset Password",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "Enter the email address you used to create your account. We'll send a 6-digit verification code to reset your password.",
                            fontSize = 14.sp,
                            color = TextSecondary,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = state.resetEmail,
                            onValueChange = { viewModel.updateResetEmail(it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("name@gmail.com", color = TextTertiary) },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryGreen,
                                unfocusedBorderColor = BorderDefault,
                                focusedContainerColor = BackgroundWhite,
                                unfocusedContainerColor = BackgroundWhite
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                        if (state.error != null && !state.error!!.startsWith("SUCCESS")) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = state.error!!,
                                fontSize = 13.sp,
                                color = StatusError
                              )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.requestPasswordReset() },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Send Verification Code", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { 
                            viewModel.clearError()
                            showForgotPasswordDialog = false 
                        }
                    ) {
                        Text("Cancel", color = TextSecondary)
                    }
                },
                containerColor = BackgroundWhite
            )
        }

        if (state.isForgotPasswordSuccess) {
            var newPasswordVisible by remember { mutableStateOf(false) }
            var confirmNewPasswordVisible by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = {
                    viewModel.resetForgotPasswordSuccess()
                    showForgotPasswordDialog = false
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.MarkEmailRead,
                            contentDescription = null,
                            tint = PrimaryGreen,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isCodeVerified) "Set New Password" else "Verify Reset Code",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TextPrimary
                        )
                    }
                },
                text = {
                    Column {
                        if (!state.isCodeVerified) {
                            val maskedEmail = if (state.resetEmail.isNotBlank()) {
                                val prefix = state.resetEmail.substringBefore("@")
                                val suffix = state.resetEmail.substringAfter("@")
                                val mask = if (prefix.length > 2) "${prefix.take(2)}••••" else "••••"
                                "$mask@$suffix"
                            } else {
                                "your email"
                            }
                            Text(
                                text = "📬 A 6-digit verification code has been sent to $maskedEmail.",
                                fontSize = 13.sp,
                                color = TextSecondary,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Verification Code", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = state.enteredCode,
                                onValueChange = { viewModel.updateEnteredCode(it) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("123456", color = TextTertiary) },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PrimaryGreen,
                                    unfocusedBorderColor = BorderDefault,
                                    focusedContainerColor = BackgroundWhite,
                                    unfocusedContainerColor = BackgroundWhite
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            if (state.error != null && !state.error!!.startsWith("SUCCESS")) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.error!!,
                                    fontSize = 12.sp,
                                    color = StatusError
                                )
                            }
                        } else {
                            Text(
                                text = "Verification successful! Please choose a new secure password.",
                                fontSize = 13.sp,
                                color = TextSecondary,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            // New Password
                            Text("New Password", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = state.newPasswordText,
                                onValueChange = { viewModel.updateNewPasswordText(it) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("••••••••", color = TextTertiary) },
                                shape = RoundedCornerShape(12.dp),
                                visualTransformation = if (newPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                                        Icon(
                                            if (newPasswordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                            null, tint = TextSecondary
                                        )
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PrimaryGreen,
                                    unfocusedBorderColor = BorderDefault,
                                    focusedContainerColor = BackgroundWhite,
                                    unfocusedContainerColor = BackgroundWhite
                                ),
                                singleLine = true
                            )
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Confirm New Password
                            Text("Confirm Password", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = state.confirmNewPasswordText,
                                onValueChange = { viewModel.updateConfirmNewPasswordText(it) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("••••••••", color = TextTertiary) },
                                shape = RoundedCornerShape(12.dp),
                                visualTransformation = if (confirmNewPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { confirmNewPasswordVisible = !confirmNewPasswordVisible }) {
                                        Icon(
                                            if (confirmNewPasswordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                            null, tint = TextSecondary
                                        )
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PrimaryGreen,
                                    unfocusedBorderColor = BorderDefault,
                                    focusedContainerColor = BackgroundWhite,
                                    unfocusedContainerColor = BackgroundWhite
                                ),
                                singleLine = true
                            )
                            
                            if (state.error != null && !state.error!!.startsWith("SUCCESS")) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.error!!,
                                    fontSize = 12.sp,
                                    color = StatusError
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    if (!state.isCodeVerified) {
                        Button(
                            onClick = { viewModel.verifyResetCode() },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                            shape = RoundedCornerShape(12.dp),
                            enabled = state.enteredCode.trim().length == 6
                        ) {
                            Text("Verify Code", color = Color.White)
                        }
                    } else {
                        Button(
                            onClick = {
                                viewModel.updatePasswordInDatabase()
                                showForgotPasswordDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                            shape = RoundedCornerShape(12.dp),
                            enabled = state.newPasswordText.isNotBlank() && state.confirmNewPasswordText.isNotBlank()
                        ) {
                            Text("Reset Password", color = Color.White)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.resetForgotPasswordSuccess()
                            showForgotPasswordDialog = false
                        }
                    ) {
                        Text("Cancel", color = TextSecondary)
                    }
                },
                containerColor = BackgroundWhite
            )
        }

        // Error
        if (state.error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = state.error!!,
                fontSize = 13.sp,
                color = StatusError
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        PrimaryButton(
            text = "Sign In",
            onClick = { viewModel.login() },
            isLoading = state.isLoading
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "By continuing, you agree to our Terms and Privacy Policy.",
            fontSize = 13.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Don't have an account? ",
                fontSize = 14.sp,
                color = TextSecondary
            )
            Text(
                text = "Sign Up",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryGreen,
                modifier = Modifier.clickable { onNavigateToSignUp() }
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun SignUpScreen(
    onSignUpSuccess: () -> Unit,
    onBack: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(state.isLoggedIn) {
        if (state.isLoggedIn) onSignUpSuccess()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundPrimary)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "DBU Connect",
                fontWeight = FontWeight.Bold,
                color = PrimaryGreen,
                fontSize = 18.sp
            )
            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(48.dp))
        }

        Column(
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = "Create Account",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Join the DBU Connect community today.",
                fontSize = 16.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Form card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = BackgroundWhite,
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Full Name
                    Text(
                        text = "Fields marked * are required.",
                        fontSize = 12.sp,
                        color = TextTertiary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    FormField(
                        label = "Full Name *",
                        value = state.name,
                        onValueChange = { viewModel.updateName(it) },
                        placeholder = "John Doe",
                        leadingIcon = Icons.Outlined.Person,
                        error = state.nameError
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Account Email
                    FormField(
                        label = "Email Address *",
                        value = state.email,
                        onValueChange = { viewModel.updateEmail(it) },
                        placeholder = "name@gmail.com",
                        leadingIcon = Icons.Outlined.Email,
                        keyboardType = KeyboardType.Email,
                        error = state.emailError
                    )

                    // Issue #7: explicit email rules, shown before the user submits
                    if (state.emailError == null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = EmailRules.HINT,
                            fontSize = 12.sp,
                            color = TextTertiary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))


                    // Phone (optional)
                    FormField(
                        label = "Phone Number (Optional)",
                        value = state.phone,
                        onValueChange = { viewModel.updatePhone(it) },
                        placeholder = "+251 911 234 567",
                        leadingIcon = Icons.Outlined.Phone,
                        keyboardType = KeyboardType.Phone
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Password
                    Text(
                        text = "Password *",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = state.password,
                        onValueChange = { viewModel.updatePassword(it) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("••••••••", color = TextTertiary) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextSecondary)
                        },
                        isError = state.passwordError != null,
                        supportingText = {
                            Text(
                                text = state.passwordError ?: "At least $MIN_PASSWORD_LENGTH characters",
                                color = if (state.passwordError != null) StatusError else TextTertiary
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    if (passwordVisible) Icons.Outlined.Visibility
                                    else Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    tint = TextSecondary
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGreen,
                            unfocusedBorderColor = BorderDefault,
                            focusedContainerColor = BackgroundPrimary,
                            unfocusedContainerColor = BackgroundPrimary
                        ),
                        singleLine = true
                    )

                    if (state.error != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = state.error!!, fontSize = 13.sp, color = StatusError)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    PrimaryButton(
                        text = "Create Account",
                        onClick = { viewModel.signUp() },
                        isLoading = state.isLoading
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "By signing up, you agree to our Terms of Service and Privacy Policy.",
                fontSize = 13.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text("Already have an account? ", fontSize = 14.sp, color = TextSecondary)
                Text(
                    "Log In",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryGreen,
                    modifier = Modifier.clickable { onBack() }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    error: String? = null
) {
    Text(
        text = label,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = TextPrimary
    )
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = TextTertiary) },
        leadingIcon = {
            Icon(leadingIcon, contentDescription = null, tint = TextSecondary)
        },
        isError = error != null,
        supportingText = error?.let { { Text(it, color = StatusError) } },
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PrimaryGreen,
            unfocusedBorderColor = BorderDefault,
            focusedContainerColor = BackgroundPrimary,
            unfocusedContainerColor = BackgroundPrimary
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true
    )
}

