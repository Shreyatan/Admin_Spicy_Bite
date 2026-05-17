package com.example.adminspicybite

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.adminspicybite.databinding.ActivityMainBinding
import com.example.adminspicybite.model.OrderModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class MainActivity : AppCompatActivity() {
    private val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }
    private lateinit var database: FirebaseDatabase
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        // Initialize Firebase
        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()

        binding.addMenu.setOnClickListener {
            startActivity(Intent(this, AddItemActivity::class.java))
        }
        binding.allItemMenu.setOnClickListener {
            startActivity(Intent(this, AllItemActivity::class.java))
        }
        binding.outfordeliverybuton.setOnClickListener {
            startActivity(Intent(this, OutForDeliveryActivity::class.java))
        }
        binding.profile.setOnClickListener {
            startActivity(Intent(this, AdminProfileActivity::class.java))
        }
        binding.createuser.setOnClickListener {
            startActivity(Intent(this, CreateUserActivity::class.java))
        }
        binding.pendingordertextView.setOnClickListener {
            startActivity(Intent(this, PendingOrderActivity::class.java))
        }
        binding.logOutButton.setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setPositiveButton("Yes") { _, _ ->
                    auth.signOut()
                    val intent = Intent(this, LoginActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    finish()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        pendingOrders()
        completedOrder()
        wholeTimeEarning()
    }

    private fun wholeTimeEarning() {
        database.reference.child("CompletedOrder")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    var total = 0
                    for (orderSnapshot in snapshot.children) {
                        val order = orderSnapshot.getValue(OrderModel::class.java)
                        val price = order?.totalPrice
                            ?.replace("₹", "")
                            ?.replace(",", "")
                            ?.trim()
                            ?.toIntOrNull() ?: 0
                        total += price
                    }
                    binding.wholeTime.text = "₹$total"
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun completedOrder() {
        val completedOrderReference = database.reference.child("CompletedOrder")
        completedOrderReference.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val count = snapshot.childrenCount.toInt()
                binding.completeOrders.text = count.toString()
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun pendingOrders() {
        val pendingOrderReference = database.reference.child("Orders")
        pendingOrderReference
            .orderByChild("status")
            .equalTo("pending")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val count = snapshot.childrenCount.toInt()
                    binding.pendingOrders.text = count.toString()
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }
}