package com.example.adminspicybite

import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Log
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.adminspicybite.databinding.ActivityCreateUserBinding
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class CreateUserActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreateUserBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateUserBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        binding.backButton.setOnClickListener {
            finish()
        }

        setupPasswordVisibilityToggle()
        setupRealTimeValidation()

        binding.createuserBtn.setOnClickListener {
            validateAndCreateUser()
        }
    }

    private fun setupPasswordVisibilityToggle() {
        var isPasswordVisible = false
        binding.eyeIcon.setOnClickListener {
            if (isPasswordVisible) {
                binding.password.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                binding.eyeIcon.setImageResource(R.drawable.eye_off)
                isPasswordVisible = false
            } else {
                binding.password.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                binding.eyeIcon.setImageResource(R.drawable.eye)
                isPasswordVisible = true
            }
            binding.password.typeface = resources.getFont(R.font.lato_regular)
            binding.password.setSelection(binding.password.text.length)
        }
    }

    private fun setupRealTimeValidation() {
        binding.phone.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val phone = s.toString()
                if (phone.isNotEmpty() && !phone.matches(Regex("^[6-9][0-9]{9}$"))) {
                    binding.phone.error = "Invalid phone number"
                } else {
                    binding.phone.error = null
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.password.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val password = s.toString()
                val pattern = Regex("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@#\$%^&+=!]).{7,}$")
                if (password.isEmpty()) {
                    binding.passwordStatus.text = ""
                } else if (password.matches(pattern)) {
                    binding.passwordStatus.text = "Strong Password ✅"
                    binding.passwordStatus.setTextColor(getColor(android.R.color.holo_green_dark))
                } else {
                    binding.passwordStatus.text = "Weak Password ❌"
                    binding.passwordStatus.setTextColor(getColor(android.R.color.holo_red_dark))
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun validateAndCreateUser() {
        val firstName = binding.firstName.text.toString().trim()
        val middleName = binding.middleName.text.toString().trim()
        val lastName = binding.lastName.text.toString().trim()
        val email = binding.email.text.toString().trim()
        val phone = binding.phone.text.toString().trim()
        val password = binding.password.text.toString().trim()

        if (firstName.isEmpty()) {
            binding.firstName.error = "Required"
            return
        }
        if (lastName.isEmpty()) {
            binding.lastName.error = "Required"
            return
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.email.error = "Valid email required"
            return
        }
        if (phone.isEmpty() || !phone.matches(Regex("^[6-9][0-9]{9}$"))) {
            binding.phone.error = "10-digit number required"
            return
        }
        if (password.length < 7) {
            Toast.makeText(this, "Password must be at least 7 characters", Toast.LENGTH_SHORT).show()
            return
        }

        createDeliveryBoyAccount(firstName, middleName, lastName, email, phone, password)
    }

    private fun createDeliveryBoyAccount(fName: String, mName: String, lName: String, email: String, phone: String, pass: String) {
        val options = FirebaseApp.getInstance().options
        val secondaryApp = try {
            FirebaseApp.initializeApp(this, options, "SecondaryApp")
        } catch (e: Exception) {
            FirebaseApp.getInstance("SecondaryApp")
        }

        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)

        secondaryAuth.createUserWithEmailAndPassword(email, pass)
            .addOnSuccessListener { result ->
                val userId = result.user?.uid ?: return@addOnSuccessListener
                val fullName = listOf(fName, mName, lName).filter { it.isNotEmpty() }.joinToString(" ")
                
                val deliveryBoyData = hashMapOf(
                    "id" to userId,
                    "firstName" to fName,
                    "middleName" to mName,
                    "lastName" to lName,
                    "name" to fullName,
                    "email" to email,
                    "phone" to phone,
                    "role" to "deliveryBoy",
                    "isAvailable" to true,
                    "assignedOrders" to 0,
                    "deliveredOrders" to 0
                )

                // Use secondaryApp to write data so it uses the new user's auth token
                val databaseUrl = options.databaseUrl ?: ""
                val database = if (databaseUrl.isNotEmpty()) {
                    FirebaseDatabase.getInstance(secondaryApp, databaseUrl).reference
                } else {
                    FirebaseDatabase.getInstance(secondaryApp).reference
                }

                database.child("DeliveryBoys").child(userId)
                    .setValue(deliveryBoyData)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Delivery Boy Added Successfully", Toast.LENGTH_SHORT).show()
                        secondaryAuth.signOut()
                        finish()
                    }
                    .addOnFailureListener { e ->
                        Log.e("CreateUser", "Database Error: ${e.message}")
                        Toast.makeText(this, "Database Error: ${e.message}", Toast.LENGTH_SHORT).show()
                        // Optionally delete the auth user if DB write fails
                        result.user?.delete()
                    }
            }
            .addOnFailureListener { e ->
                Log.e("CreateUser", "Auth Error: ${e.message}")
                Toast.makeText(this, "Auth Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
}
