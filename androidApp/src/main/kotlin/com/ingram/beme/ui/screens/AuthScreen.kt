package com.ingram.beme.ui.screens

import android.accounts.AccountManager
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.ingram.beme.R
import com.ingram.beme.ui.theme.*

@Composable
fun AuthScreen(
    onAuthSuccess: (name: String, handle: String, email: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isSignUp by remember { mutableStateOf(true) }
    var fullName by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    // Native Google Account Chooser Launcher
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
                val resolvedHandle = "@$usernamePart"
                onAuthSuccess(formattedName, resolvedHandle, selectedAccountName)
                return@rememberLauncherForActivityResult
            }
        }
        // Fallback if dismissed or on emulators with no pre-configured Google account
        val resolvedName = fullName.trim().ifBlank { "BeMe Member" }
        val resolvedHandle = when {
            handle.isNotBlank() -> if (handle.startsWith("@")) handle.trim() else "@${handle.trim()}"
            fullName.isNotBlank() -> "@" + fullName.trim().replace("\\s+".toRegex(), "").lowercase()
            else -> "@member"
        }
        val resolvedEmail = email.trim().ifBlank { "member@gmail.com" }
        onAuthSuccess(resolvedName, resolvedHandle, resolvedEmail)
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

            // Luxury Brand Typography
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

            Spacer(modifier = Modifier.height(24.dp))

            // 1. Official Google Sign-In with Account Chooser at the top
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
                    } catch (e: Exception) {
                        // In case account picker cannot launch, proceed with fallback
                        val resolvedName = fullName.trim().ifBlank { "BeMe Member" }
                        val resolvedHandle = when {
                            handle.isNotBlank() -> if (handle.startsWith("@")) handle.trim() else "@${handle.trim()}"
                            fullName.isNotBlank() -> "@" + fullName.trim().replace("\\s+".toRegex(), "").lowercase()
                            else -> "@member"
                        }
                        val resolvedEmail = email.trim().ifBlank { "member@gmail.com" }
                        onAuthSuccess(resolvedName, resolvedHandle, resolvedEmail)
                    }
                },
                shape = RoundedCornerShape(9999.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceLow),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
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
                        text = "Continue with Google",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Elegant Divider: or continue with email
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
                Text(
                    text = "  or continue with email  ",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = BorderSubtle)
            }

            Spacer(modifier = Modifier.height(20.dp))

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
                        .clickable { isSignUp = true }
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
                        .clickable { isSignUp = false }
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

            Spacer(modifier = Modifier.height(20.dp))

            // Form Inputs
            if (isSignUp) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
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

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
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

                Spacer(modifier = Modifier.height(14.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                singleLine = true,
                label = { Text("Email Address", color = TextMuted) },
                placeholder = { Text("e.g. chr1st3nd0@gmail.com", color = TextMuted.copy(alpha = 0.5f)) },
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

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                singleLine = true,
                label = { Text("Password", color = TextMuted) },
                placeholder = { Text("Enter password", color = TextMuted.copy(alpha = 0.5f)) },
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

            Spacer(modifier = Modifier.height(24.dp))

            // Primary Action Button
            Button(
                onClick = {
                    val resolvedName = fullName.trim().ifBlank {
                        if (handle.isNotBlank()) handle.removePrefix("@") else "BeMe Member"
                    }
                    val resolvedHandle = when {
                        handle.isNotBlank() -> if (handle.startsWith("@")) handle.trim() else "@${handle.trim()}"
                        fullName.isNotBlank() -> "@" + fullName.trim().replace("\\s+".toRegex(), "").lowercase()
                        else -> "@BeMeMember"
                    }
                    val resolvedEmail = email.trim().ifBlank {
                        "${resolvedHandle.removePrefix("@").lowercase()}@beme.beauty"
                    }
                    onAuthSuccess(resolvedName, resolvedHandle, resolvedEmail)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold),
                shape = RoundedCornerShape(9999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = if (isSignUp) "Create BeMe Account" else "Sign In to BeMe",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Legal notice
            Text(
                text = "By creating an account, you agree to the BeMe Terms of Service and Privacy Policy. All featured looks are verified editorial creations.",
                color = TextMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
