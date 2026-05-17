package com.example.adminspicybite

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.adminspicybite.adapter.PendingOrderAdapter
import com.example.adminspicybite.databinding.ActivityPendingOrderBinding
import com.example.adminspicybite.model.DeliveryBoy
import com.example.adminspicybite.model.OrderModel
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlin.concurrent.thread

class PendingOrderActivity : AppCompatActivity(), PendingOrderAdapter.OnItemClicked {
    private lateinit var binding: ActivityPendingOrderBinding
    private var deliveryBoyList = ArrayList<DeliveryBoy>()
    private lateinit var database: FirebaseDatabase
    private var listOfName: MutableList<String> = mutableListOf()
    private var listOfTotalPrice: MutableList<String> = mutableListOf()
    private var listOfImageFirstOrder: MutableList<String> = mutableListOf()
    private var listOfOrderItem: ArrayList<OrderModel> = arrayListOf()
    private lateinit var databaseOrderDetails: DatabaseReference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPendingOrderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        database = FirebaseDatabase.getInstance()
        databaseOrderDetails = database.reference.child("Orders")
        
        loadDeliveryBoys()
        getOrderDetails()
        
        binding.backButton.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun loadDeliveryBoys() {
        FirebaseDatabase.getInstance().reference
            .child("DeliveryBoys")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    thread {
                        val tempBoyList = ArrayList<DeliveryBoy>()
                        for (snap in snapshot.children) {
                            val boy = snap.getValue(DeliveryBoy::class.java)
                            if (boy != null) {
                                boy.id = snap.key
                                tempBoyList.add(boy)
                            }
                        }
                        runOnUiThread {
                            deliveryBoyList.clear()
                            deliveryBoyList.addAll(tempBoyList)
                        }
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun getOrderDetails() {
        databaseOrderDetails
            .orderByChild("status")
            .equalTo("pending")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    thread {
                        val tempOrders = ArrayList<OrderModel>()
                        for (orderSnapshot in snapshot.children) {
                            val order = orderSnapshot.getValue(OrderModel::class.java)
                            if (order != null) {
                                order.itemPushKey = orderSnapshot.key
                                tempOrders.add(order)
                            }
                        }
                        runOnUiThread {
                            listOfOrderItem.clear()
                            listOfOrderItem.addAll(tempOrders)
                            addDataToListForRecyclerView()
                        }
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun addDataToListForRecyclerView() {
        thread {
            val names = mutableListOf<String>()
            val prices = mutableListOf<String>()
            val images = mutableListOf<String>()
            
            for (orderItem in listOfOrderItem) {
                orderItem.userName?.let { names.add(it) }
                orderItem.totalPrice?.let { prices.add(it) }
                val firstImage = orderItem.foodImages?.firstOrNull()
                if (!firstImage.isNullOrEmpty()) {
                    images.add(firstImage)
                }
            }
            
            runOnUiThread {
                listOfName.clear()
                listOfName.addAll(names)
                listOfTotalPrice.clear()
                listOfTotalPrice.addAll(prices)
                listOfImageFirstOrder.clear()
                listOfImageFirstOrder.addAll(images)
                setAdapter()
            }
        }
    }

    private fun setAdapter() {
        if (binding.pendingorderrecyclerview.layoutManager == null) {
            binding.pendingorderrecyclerview.layoutManager = LinearLayoutManager(this)
        }
        val adapter = PendingOrderAdapter(this, listOfName, listOfTotalPrice, listOfImageFirstOrder, this)
        binding.pendingorderrecyclerview.adapter = adapter
    }

    override fun onItemClickListener(position: Int) {
        val intent = Intent(this, OrderDetailsActivity::class.java)
        if (position < listOfOrderItem.size) {
            val userOrderDetails = listOfOrderItem[position]
            intent.putExtra("UserOrderDetails", userOrderDetails)
            startActivity(intent)
        }
    }

    override fun onItemAcceptClickListener(position: Int) {
        if (position < listOfOrderItem.size) {
            updateOrderAcceptStatus(position)
            val order = listOfOrderItem[position]
            val orderId = order.itemPushKey ?: return
            showDeliveryBoyDialog(orderId, position)
        }
    }

    private fun showDeliveryBoyDialog(orderId: String, position: Int) {
        if (deliveryBoyList.isEmpty()) {
            Toast.makeText(this, "No Delivery Boys Found", Toast.LENGTH_SHORT).show()
            return
        }

        val names = deliveryBoyList.map { boy ->
            "${boy.name ?: "Unknown"} (Orders: ${boy.assignedOrders})"
        }.toTypedArray()

        android.app.AlertDialog.Builder(this)
            .setTitle("Select Delivery Boy")
            .setItems(names) { _, which ->
                val selectedBoy = deliveryBoyList[which]
                selectedBoy.id?.let { assignOrder(orderId, it, position) }
            }
            .show()
    }

    private fun assignOrder(orderId: String, deliveryBoyId: String, position: Int) {
        val boyRef = FirebaseDatabase.getInstance().reference.child("DeliveryBoys").child(deliveryBoyId)

        boyRef.child("activeDrops").get().addOnSuccessListener { snapshot ->
            val activeDrops = snapshot.getValue(Int::class.java) ?: 0
            if (activeDrops >= 1) {
                Toast.makeText(this, "Delivery Boy already busy 🚫", Toast.LENGTH_SHORT).show()
                return@addOnSuccessListener
            }

            val updates = hashMapOf<String, Any>("status" to "assigned", "assignedTo" to deliveryBoyId)
            FirebaseDatabase.getInstance().reference.child("Orders").child(orderId).updateChildren(updates)

            boyRef.child("assignedOrders").setValue(ServerValue.increment(1))
            boyRef.child("activeDrops").setValue(ServerValue.increment(1))

            Toast.makeText(this, "Order Assigned ✅", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onItemDispatchClickListener(position: Int) {
        if (position < listOfOrderItem.size) {
            val order = listOfOrderItem[position]
            val orderId = order.itemPushKey ?: return
            
            val updates = hashMapOf<String, Any>("status" to "out_for_delivery")
            FirebaseDatabase.getInstance().reference.child("Orders").child(orderId).updateChildren(updates)

            order.userUid?.let { uid ->
                FirebaseDatabase.getInstance().reference
                    .child("user").child(uid).child("BuyHistory").child(orderId)
                    .child("paymentReceived").setValue(false)
            }
            statusUpdateOrderDetails(orderId)
        }
    }

    private fun statusUpdateOrderDetails(dispatchItemPushKey: String) {
        val updates = hashMapOf<String, Any>("status" to "out_for_delivery")
        FirebaseDatabase.getInstance().reference.child("Orders").child(dispatchItemPushKey).updateChildren(updates)
            .addOnSuccessListener { Toast.makeText(this, "Order Dispatched", Toast.LENGTH_SHORT).show() }
    }

    private fun updateOrderAcceptStatus(position: Int) {
        val order = listOfOrderItem[position]
        val userId = order.userUid ?: return
        val orderId = order.itemPushKey ?: return

        val rootRef = FirebaseDatabase.getInstance().reference
        rootRef.child("user").child(userId).child("BuyHistory").child(orderId).child("orderAccepted").setValue(true)
        rootRef.child("Orders").child(orderId).child("orderAccepted").setValue(true)
    }
}
