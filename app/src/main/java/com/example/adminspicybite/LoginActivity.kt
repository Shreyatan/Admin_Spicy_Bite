package com.example.adminspicybite

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.adminspicybite.databinding.ActivityLoginBinding
import com.example.adminspicybite.model.UserModel
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase

class LoginActivity : AppCompatActivity() {
    private var userName: String? = null
    private var nameOfRestaurant: String? = null
    private lateinit var email: String
    private lateinit var password: String

    private lateinit var auth: FirebaseAuth
    private lateinit var database: DatabaseReference
    private lateinit var googleSignInClient: GoogleSignInClient

    private val binding: ActivityLoginBinding by lazy { ActivityLoginBinding.inflate(layoutInflater) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        val googleSignInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()

        // Initialize Firebase Auth
        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance().reference
        // Initialize Google Sign-In
        googleSignInClient = GoogleSignIn.getClient(this, googleSignInOptions)

        binding.loginbutton.setOnClickListener {
            email = binding.emailOrPhone.text.toString().trim()
            password = binding.password.text.toString().trim()

            if (email.isBlank() || password.isBlank()) {
                Toast.makeText(this, "Please fill all the details", Toast.LENGTH_SHORT).show()
            } else if (!isValidEmail(email)) {
                binding.emailOrPhone.error = "Enter valid email"
            } else {
                loginUser(email, password)
            }
        }

        binding.googlebutton.setOnClickListener {
            val signInIntent = googleSignInClient.signInIntent
            launcher.launch(signInIntent)
        }

        binding.donthavebutton.setOnClickListener {
            val intent = Intent(this, SignUpActivity::class.java)
            startActivity(intent)
        }

        setupPasswordVisibility()

        binding.forgotpassword.setOnClickListener {
            val emailStr = binding.emailOrPhone.text.toString().trim()
            if (isValidEmail(emailStr)) {
                sendPasswordResetLink(emailStr)
            } else {
                Toast.makeText(this, "Enter a valid email", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupPasswordVisibility() {
        var isPasswordVisible = false
        binding.eyeIcon.setOnClickListener {
            if (isPasswordVisible) {
                binding.password.inputType =
                    android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                binding.eyeIcon.setImageResource(R.drawable.eye_off)
                isPasswordVisible = false
            } else {
                binding.password.inputType =
                    android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                binding.eyeIcon.setImageResource(R.drawable.eye)
                isPasswordVisible = true
            }
            binding.password.typeface = resources.getFont(R.font.lato_regular)
            binding.password.setSelection(binding.password.text.length)
        }
    }

    private fun sendPasswordResetLink(email: String) {
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Toast.makeText(this, "Reset link sent to your email", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "Failed: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                }
            }
    }

    private fun isValidEmail(email: String): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    private fun loginUser(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    updateUI(auth.currentUser)
                } else {
                    val exception = task.exception?.message
                    if (exception != null && exception.contains("no user record", true)) {
                        Toast.makeText(this, "Account does not exist. Please sign up.", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Login Failed: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
    }

    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            if (task.isSuccessful) {
                val account: GoogleSignInAccount = task.result
                val credential = GoogleAuthProvider.getCredential(account.idToken, null)
                auth.signInWithCredential(credential).addOnCompleteListener { signInTask ->
                    if (signInTask.isSuccessful) {
                        val user = auth.currentUser
                        val uid = user?.uid ?: return@addOnCompleteListener
                        database.child("admin").child(uid).get().addOnSuccessListener { snapshot ->
                            if (snapshot.exists()) {
                                updateUI(user)
                            } else {
                                val adminData = UserModel(
                                    userName = user.displayName ?: "Admin",
                                    nameOfRestaurant = "Not Available",
                                    email = user.email ?: "",
                                    role = "admin"
                                )
                                // Fixed Race Condition: Wait for save to complete before updateUI
                                database.child("admin").child(uid).setValue(adminData)
                                    .addOnSuccessListener {
                                        updateUI(user)
                                    }
                                    .addOnFailureListener { e ->
                                        Toast.makeText(this, "Failed to create admin data: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        }.addOnFailureListener { e ->
                            // This catches the 'Permission Denied' error
                            Toast.makeText(this, "Database error: ${e.message}. Check Firebase Rules.", Toast.LENGTH_LONG).show()
                            Log.e("FirebaseError", "Error checking admin status", e)
                        }
                    } else {
                        Toast.makeText(this, "Google Sign-In Failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val currentUser: FirebaseUser? = auth.currentUser
        if (currentUser != null) {
            updateUI(currentUser)
        }
    }

    private fun updateUI(user: FirebaseUser?) {
        val uid = user?.uid ?: return
        database.child("admin").child(uid).get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    Toast.makeText(this, "Login Successful", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                } else {
                    Toast.makeText(this, "Access Denied! Not an Admin", Toast.LENGTH_SHORT).show()
                    auth.signOut()
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Database error: ${it.message}. Check Firebase Rules.", Toast.LENGTH_LONG).show()
                Log.e("FirebaseError", "updateUI get failed", it)
            }
    }
}
