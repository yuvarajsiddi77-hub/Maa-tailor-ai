package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customer_orders")
data class CustomerOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerName: String,
    val phoneNumber: String,
    val measurementsNotes: String,
    val designTitle: String,
    val designDescription: String,
    val designTailorNotes: String,
    val optionsSummary: String,
    val deliveryDateMillis: Long,
    val stitchingPrice: String,
    val fabricImagePath: String?,
    val designImagePath: String?,
    val status: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
