package com.ingram.beme.ui.screens

import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.UserProfileChangeRequest
import com.ingram.beme.R
import com.ingram.beme.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun AuthScreen(
    prefillName: String = "",
    prefillHandle: String = "",
    prefillEmail: String = "",
    upgradePrompt: String? = null,
    onAuthSuccess: (uid: String, name: String, handle: String, email: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseAuth = remember { FirebaseAuth.getInstance() }

    // Default to clean Sign In screen (matching simplified reference layout)
    var isSignUp by remember { mutableStateOf(false) }
    var handle by remember { mutableStateOf(prefillHandle.removePrefix("@")) }
    var email by remember { mutableStateOf(prefillEmail) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf(upgradePrompt) }

    val accountChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val selectedAccountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!selectedAccountName.isNullOrBlank()) {
                val usernamePart = selectedAccountName.substringBefore("@")
                email = selectedAccountName
                if (handle.isBlank()) handle = usernamePart
                isSignUp = false
                errorMessage = null
                infoMessage = "Enter your password to sign in with $selectedAccountName"
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedBorderColor = ChampagneGold,
        unfocusedBorderColor = BorderSubtle,
        focusedContainerColor = SurfaceLow,
        unfocusedContainerColor = SurfaceLow
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        color = NeutralAlabaster
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Compact Brand Emblem
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, ChampagneGold, CircleShape)
                        .background(SurfaceMid),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = "BeMe",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Crisp Heading & Subtitle
                Text(
                    text = if (isSignUp) "Create Account" else "Welcome Back",
                    color = TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isSignUp) "Join BeMe to share looks and beauty tags" else "Sign in to your BeMe account",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                if (!infoMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = infoMessage!!,
                        color = ChampagneGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Username (only in Sign Up mode)
                if (isSignUp) {
                    OutlinedTextField(
                        value = handle,
                        onValueChange = { handle = it.replace("@", "").replace(" ", ""); errorMessage = null },
                        singleLine = true,
                        placeholder = { Text("Username", color = TextMuted) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Person, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
                        },
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Email Input
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.trim(); errorMessage = null },
                    singleLine = true,
                    placeholder = { Text("Email", color = TextMuted) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Email, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
                    },
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Password Input with Visibility Toggle
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMessage = null },
                    singleLine = true,
                    placeholder = { Text("Password", color = TextMuted) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isSignUp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Forgot password?",
                            color = ChampagneGold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable(enabled = !isLoading) {
                                    val targetEmail = email.trim()
                                    if (targetEmail.isBlank() || !targetEmail.contains("@")) {
                                        errorMessage = "Enter your email first to reset your password."
                                    } else {
                                        scope.launch {
                                            isLoading = true
                                            errorMessage = null
                                            try {
                                                firebaseAuth.sendPasswordResetEmail(targetEmail).await()
                                                infoMessage = "Reset link sent to $targetEmail"
                                            } catch (t: Throwable) {
                                                errorMessage = t.localizedMessage ?: "Could not send reset email."
                                            } finally {
                                                isLoading = false
                                            }
                                        }
                                    }
                                }
                                .padding(vertical = 4.dp)
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorMessage!!,
                        color = Color(0xFFB71C1C),
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Primary CTA Pill Button
                Button(
                    enabled = !isLoading,
                    onClick = {
                        val cleanEmail = email.trim()
                        val cleanPassword = password
                        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
                            errorMessage = "Please enter a valid email address."
                            return@Button
                        }
                        if (cleanPassword.length < 6) {
                            errorMessage = "Password must be at least 6 characters."
                            return@Button
                        }
                        if (isSignUp) {
                            val candidateHandle = handle.trim().removePrefix("@")
                            if (candidateHandle.isNotBlank() && (candidateHandle.length < 3 || !candidateHandle.matches(Regex("^[A-Za-z0-9._]+$")))) {
                                errorMessage = "Username must be 3–24 letters, numbers, dots, or underscores."
                                return@Button
                            }
                        }

                        scope.launch {
                            isLoading = true
                            errorMessage = null
                            try {
                                if (isSignUp) {
                                    val result = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, cleanPassword).await()
                                    val fbUser = result.user ?: throw IllegalStateException("Account creation failed.")
                                    val resolvedHandle = handle.trim().removePrefix("@").ifBlank {
                                        cleanEmail.substringBefore("@").replace(Regex("[^A-Za-z0-9._]"), "")
                                    }.ifBlank { "member" }
                                    val resolvedName = prefillName.trim().ifBlank { resolvedHandle }
                                    try {
                                        fbUser.updateProfile(
                                            UserProfileChangeRequest.Builder()
                                                .setDisplayName(resolvedName)
                                                .build()
                                        ).await()
                                    } catch (_: Throwable) { }
                                    onAuthSuccess(fbUser.uid, resolvedName, resolvedHandle, cleanEmail)
                                } else {
                                    val result = firebaseAuth.signInWithEmailAndPassword(cleanEmail, cleanPassword).await()
                                    val fbUser = result.user ?: throw IllegalStateException("Sign-in failed.")
                                    val emailPrefix = cleanEmail.substringBefore("@").replace(Regex("[^A-Za-z0-9._]"), "")
                                    val resolvedHandle = handle.trim().removePrefix("@").ifBlank { emailPrefix.ifBlank { "member" } }
                                    val resolvedName = fbUser.displayName?.takeIf { it.isNotBlank() }
                                        ?: prefillName.trim().ifBlank { resolvedHandle }
                                    onAuthSuccess(fbUser.uid, resolvedName, resolvedHandle, cleanEmail)
                                }
                            } catch (_: FirebaseAuthUserCollisionException) {
                                errorMessage = "An account with this email already exists. Try signing in."
                                isSignUp = false
                            } catch (_: FirebaseAuthInvalidUserException) {
                                errorMessage = "No account found for this email. Tap Sign Up below."
                            } catch (_: FirebaseAuthInvalidCredentialsException) {
                                errorMessage = "Incorrect email or password."
                            } catch (t: Throwable) {
                                errorMessage = t.localizedMessage ?: "Authentication failed."
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                    shape = RoundedCornerShape(9999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = if (isSignUp) "Create Account" else "Sign In",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Subtle "Or" Divider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
                    Text(
                        text = "  Or  ",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Clean Compact Google Button
                OutlinedButton(
                    onClick = {
                        try {
                            val chooseAccountIntent = AccountManager.newChooseAccountIntent(
                                null, null, arrayOf("com.google"), null, null, null, null
                            )
                            accountChooserLauncher.launch(chooseAccountIntent)
                        } catch (_: Exception) {
                            infoMessage = "Enter your email and password above."
                        }
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(9999.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceLow),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_google_logo),
                            contentDescription = "Google",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Bottom Inline Mode Switch
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isSignUp) "Already have an account? " else "Don't have an account? ",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (isSignUp) "Sign In" else "Sign Up",
                        color = ChampagneGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(enabled = !isLoading) {
                            isSignUp = !isSignUp
                            errorMessage = null
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Minimal Single-Line Legal Footer
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Privacy Policy",
                        color = TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clickable {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://beme-782f8.web.app/privacy")))
                                } catch (_: Throwable) { }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text("·", color = TextMuted, fontSize = 11.sp)
                    Text(
                        text = "Terms of Service",
                        color = TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clickable {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://beme-782f8.web.app/terms")))
                                } catch (_: Throwable) { }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
