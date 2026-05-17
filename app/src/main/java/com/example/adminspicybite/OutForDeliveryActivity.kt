package com.example.adminspicybite

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.adminspicybite.adapter.OutForDeliveryAdapter
import com.example.adminspicybite.databinding.ActivityOutForDeliveryBinding
import com.example.adminspicybite.model.OrderModel
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlin.concurrent.thread

class OutForDeliveryActivity : AppCompatActivity() {
    private val binding: ActivityOutForDeliveryBinding by lazy {
        ActivityOutForDeliveryBinding.inflate(layoutInflater)
    }
    private var listOfCompleteOrderList: ArrayList<OrderModel> = arrayListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        
        binding.backButton.setOnClickListener {
            finish()
        }
        
        retrieveOutForDeliveryOrders()
    }

    private fun retrieveOutForDeliveryOrders() {
        val ref = FirebaseDatabase.getInstance().reference.child("Orders")

        ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                // Perform data processing in a background thread to prevent ANR
                thread {
                    val tempOrders = ArrayList<OrderModel>()
                    for (orderSnapshot in snapshot.children) {
                        val order = orderSnapshot.getValue(OrderModel::class.java)
                        if (order != null) {
                            tempOrders.add(order)
                        }
                    }
                    tempOrders.reverse()

                    // Update UI on the main thread
                    runOnUiThread {
                        listOfCompleteOrderList.clear()
                        listOfCompleteOrderList.addAll(tempOrders)
                        setDataIntoRecyclerView()
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun setDataIntoRecyclerView() {
        binding.DeliveryRecycleView.layoutManager = LinearLayoutManager(this)
        val adapter = OutForDeliveryAdapter(listOfCompleteOrderList)
        binding.DeliveryRecycleView.adapter = adapter
    }
}
