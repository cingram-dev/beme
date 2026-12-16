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

    var isSignUp by remember { mutableStateOf(prefillEmail.isBlank()) }
    var fullName by remember { mutableStateOf(prefillName) }
    var handle by remember { mutableStateOf(prefillHandle.removePrefix("@")) }
    var email by remember { mutableStateOf(prefillEmail) }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf(upgradePrompt) }

    // Native Google Account Chooser pre-fills account email cleanly for Firebase Authentication
    val accountChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val selectedAccountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!selectedAccountName.isNullOrBlank()) {
                val usernamePart = selectedAccountName.substringBefore("@")
                val formattedName = usernamePart
                    .replace(".", " ")
                    .replace("_", " ")
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }
                    .ifBlank { "BeMe Member" }
                email = selectedAccountName
                if (fullName.isBlank()) fullName = formattedName
                if (handle.isBlank()) handle = usernamePart
                isSignUp = false
                errorMessage = null
                infoMessage = "Selected $selectedAccountName — enter your password to sign in (or tap Create Account if new)."
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = CaviarObsidian
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // App Monogram & Icon
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, ChampagneGold, CircleShape)
                    .background(SurfaceMid),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = "BeMe Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "BeMe",
                color = ChampagneGold,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = "HAUTE BEAUTY & CURATED LOOKS",
                color = SilkIvory.copy(alpha = 0.7f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.sp
            )

            if (!infoMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ChampagneGold.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = infoMessage!!,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Google Account Picker shortcut
            OutlinedButton(
                onClick = {
                    try {
                        val chooseAccountIntent = AccountManager.newChooseAccountIntent(
                            null,
                            null,
                            arrayOf("com.google"),
                            null,
                            null,
                            null,
                            null
                        )
                        accountChooserLauncher.launch(chooseAccountIntent)
                    } catch (_: Exception) {
                        infoMessage = "Sign in or create an account below with your email and password."
                    }
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(9999.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceLow),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_google_logo),
                        contentDescription = "Google Logo",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Choose Google Account",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
                Text(
                    text = "  email & password  ",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Tab Selector: Create Account vs Sign In
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceMid, RoundedCornerShape(16.dp))
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSignUp) ChampagneGold else Color.Transparent)
                        .clickable(enabled = !isLoading) {
                            isSignUp = true
                            errorMessage = null
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Create Account",
                        color = if (isSignUp) Color.White else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (!isSignUp) ChampagneGold else Color.Transparent)
                        .clickable(enabled = !isLoading) {
                            isSignUp = false
                            errorMessage = null
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sign In",
                        color = if (!isSignUp) Color.White else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Form Inputs
            if (isSignUp) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; errorMessage = null },
                    singleLine = true,
                    label = { Text("Full Name", color = TextMuted) },
                    placeholder = { Text("e.g. Christopher Ingram", color = TextMuted.copy(alpha = 0.5f)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SilkIvory,
                        unfocusedTextColor = SilkIvory,
                        focusedBorderColor = ChampagneGold,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = SurfaceLow,
                        unfocusedContainerColor = SurfaceLow
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.replace("@", "").replace(" ", ""); errorMessage = null },
                    singleLine = true,
                    label = { Text("Username", color = TextMuted) },
                    placeholder = { Text("e.g. chr1st3nd0", color = TextMuted.copy(alpha = 0.5f)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SilkIvory,
                        unfocusedTextColor = SilkIvory,
                        focusedBorderColor = ChampagneGold,
                        unfocusedBorderColor = BorderSubtle,
                        focusedContainerColor = SurfaceLow,
                        unfocusedContainerColor = SurfaceLow
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it.trim(); errorMessage = null },
                singleLine = true,
                label = { Text("Email Address", color = TextMuted) },
                placeholder = { Text("name@example.com", color = TextMuted.copy(alpha = 0.5f)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = SilkIvory,
                    unfocusedTextColor = SilkIvory,
                    focusedBorderColor = ChampagneGold,
                    unfocusedBorderColor = BorderSubtle,
                    focusedContainerColor = SurfaceLow,
                    unfocusedContainerColor = SurfaceLow
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; errorMessage = null },
                singleLine = true,
                label = { Text("Password", color = TextMuted) },
                placeholder = { Text("Minimum 6 characters", color = TextMuted.copy(alpha = 0.5f)) },
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = SilkIvory,
                    unfocusedTextColor = SilkIvory,
                    focusedBorderColor = ChampagneGold,
                    unfocusedBorderColor = BorderSubtle,
                    focusedContainerColor = SurfaceLow,
                    unfocusedContainerColor = SurfaceLow
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (!isSignUp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        enabled = !isLoading,
                        onClick = {
                            val targetEmail = email.trim()
                            if (targetEmail.isBlank() || !targetEmail.contains("@")) {
                                errorMessage = "Enter your email address first to reset your password."
                            } else {
                                scope.launch {
                                    isLoading = true
                                    errorMessage = null
                                    try {
                                        firebaseAuth.sendPasswordResetEmail(targetEmail).await()
                                        infoMessage = "Password reset link sent to $targetEmail"
                                    } catch (t: Throwable) {
                                        errorMessage = t.localizedMessage ?: "Could not send reset email."
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            }
                        }
                    ) {
                        Text(
                            text = "Forgot Password?",
                            color = ChampagneGold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFD32F2F).copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, Color(0xFFD32F2F).copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage!!,
                        color = Color(0xFFB71C1C),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Primary Firebase Auth Action Button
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
                            errorMessage = "Username must be 3–24 characters using letters, numbers, dots, or underscores."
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
                                val resolvedName = fullName.trim().ifBlank { resolvedHandle }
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
                                    ?: fullName.trim().ifBlank { resolvedHandle }
                                onAuthSuccess(fbUser.uid, resolvedName, resolvedHandle, cleanEmail)
                            }
                        } catch (_: FirebaseAuthUserCollisionException) {
                            errorMessage = "An account with this email already exists. Switch to Sign In."
                            isSignUp = false
                        } catch (_: FirebaseAuthInvalidUserException) {
                            errorMessage = "No BeMe account found for this email. Switch to Create Account."
                        } catch (_: FirebaseAuthInvalidCredentialsException) {
                            errorMessage = "Incorrect email or password. Please try again."
                        } catch (t: Throwable) {
                            errorMessage = t.localizedMessage ?: "Authentication failed. Check your connection."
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
                        text = if (isSignUp) "Create BeMe Account" else "Sign In to BeMe",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Legal Links (hosted on Firebase Hosting /privacy & /terms)
            Text(
                text = "By continuing, you agree to the BeMe Terms of Service and Privacy Policy.",
                color = TextMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://beme-782f8.web.app/privacy")))
                    } catch (_: Throwable) { }
                }) {
                    Text("Privacy Policy", color = ChampagneGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://beme-782f8.web.app/terms")))
                    } catch (_: Throwable) { }
                }) {
                    Text("Terms of Service", color = ChampagneGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
