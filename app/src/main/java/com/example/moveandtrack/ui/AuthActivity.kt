package com.example.moveandtrack.ui

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.moveandtrack.R
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class AuthActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var googleSignInClient: GoogleSignInClient

    private lateinit var editEmail: TextInputEditText
    private lateinit var editPassword: TextInputEditText
    private lateinit var editConfirmPassword: TextInputEditText
    private lateinit var confirmPasswordLayout: TextInputLayout
    private lateinit var emailAuthBtn: MaterialButton
    private lateinit var toggleText: TextView

    private var isSignUpMode = false

    private val signInLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            firebaseAuthWithGoogle(account.idToken!!)
        } catch (e: ApiException) {
            Log.e("AUTH_DEBUG", "Google sign-in failed: ${e.statusCode}", e)
            showError("Sign-in failed (code ${e.statusCode})", e.message)
        } catch (e: Exception) {
            Log.e("AUTH_DEBUG", "Unexpected error", e)
            showError("Unexpected error", e.message)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_auth)

        auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) {
            goToMain()
            return
        }

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        editEmail           = findViewById(R.id.edit_email)
        editPassword        = findViewById(R.id.edit_password)
        editConfirmPassword = findViewById(R.id.edit_confirm_password)
        confirmPasswordLayout = findViewById(R.id.layout_confirm_password)
        emailAuthBtn        = findViewById(R.id.btn_email_auth)
        toggleText          = findViewById(R.id.text_toggle_mode)

        emailAuthBtn.setOnClickListener { onEmailAuthClicked() }
        toggleText.setOnClickListener  { toggleMode() }

        findViewById<MaterialButton>(R.id.btn_google_sign_in).setOnClickListener {
            googleSignInClient.signOut().addOnCompleteListener {
                signInLauncher.launch(googleSignInClient.signInIntent)
            }
        }
    }

    private fun toggleMode() {
        isSignUpMode = !isSignUpMode
        confirmPasswordLayout.visibility = if (isSignUpMode) View.VISIBLE else View.GONE
        emailAuthBtn.text = if (isSignUpMode) "Create Account" else "Sign In"
        toggleText.text   = if (isSignUpMode)
            "Already have an account? Sign In"
        else
            "Don't have an account? Sign Up"
    }

    private fun onEmailAuthClicked() {
        val email    = editEmail.text?.toString()?.trim() ?: ""
        val password = editPassword.text?.toString() ?: ""

        if (email.isEmpty()) {
            editEmail.error = "Enter your email"; return
        }
        if (password.length < 6) {
            editPassword.error = "Password must be at least 6 characters"; return
        }
        if (isSignUpMode) {
            val confirm = editConfirmPassword.text?.toString() ?: ""
            if (password != confirm) {
                editConfirmPassword.error = "Passwords do not match"; return
            }
            signUpWithEmail(email, password)
        } else {
            signInWithEmail(email, password)
        }
    }

    private fun signInWithEmail(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener {
                ensureUserDocument(auth.currentUser!!.uid, null, email)
                goToMain()
            }
            .addOnFailureListener { e ->
                Log.e("AUTH_DEBUG", "Email sign-in failed", e)
                showError("Sign-in failed", friendlyMessage(e))
            }
    }

    private fun signUpWithEmail(email: String, password: String) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener {
                ensureUserDocument(auth.currentUser!!.uid, null, email)
                goToMain()
            }
            .addOnFailureListener { e ->
                Log.e("AUTH_DEBUG", "Email sign-up failed", e)
                showError("Registration failed", friendlyMessage(e))
            }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser!!
                    Log.d("AUTH_DEBUG", "Google sign-in success: ${user.uid}")
                    ensureUserDocument(user.uid, user.displayName, user.email)
                    goToMain()
                } else {
                    val errorMsg = task.exception?.message ?: "Unknown error"
                    Log.e("AUTH_DEBUG", "Firebase auth failed: $errorMsg", task.exception)
                    showError("Firebase authentication failed", errorMsg)
                }
            }
    }

    private fun ensureUserDocument(uid: String, displayName: String?, email: String?) {
        val userRef = FirebaseFirestore.getInstance().collection("users").document(uid)
        userRef.get().addOnSuccessListener { doc ->
            if (!doc.exists()) {
                userRef.set(hashMapOf(
                    "name"      to (displayName ?: email?.substringBefore("@") ?: ""),
                    "email"     to email,
                    "createdAt" to FieldValue.serverTimestamp()
                ))
            }
        }
    }

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun friendlyMessage(e: Exception): String {
        val msg = e.message ?: ""
        return when {
            msg.contains("EMAIL_NOT_FOUND") || msg.contains("no user record")
                -> "No account found with that email."
            msg.contains("WRONG_PASSWORD") || msg.contains("INVALID_LOGIN_CREDENTIALS") || msg.contains("invalid credential")
                -> "Incorrect email or password."
            msg.contains("EMAIL_EXISTS") || msg.contains("email address is already in use")
                -> "An account with this email already exists."
            msg.contains("WEAK_PASSWORD") || msg.contains("weak-password")
                -> "Password must be at least 6 characters."
            msg.contains("INVALID_EMAIL") || msg.contains("badly formatted")
                -> "Please enter a valid email address."
            else -> msg.ifEmpty { "Unknown error" }
        }
    }

    private fun showError(title: String, message: String?) {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message ?: "No details available")
            .setPositiveButton("OK", null)
            .show()
    }
}
