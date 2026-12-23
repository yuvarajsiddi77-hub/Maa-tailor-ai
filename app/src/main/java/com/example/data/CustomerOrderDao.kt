package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerOrderDao {
    @Query("SELECT * FROM customer_orders ORDER BY createdAtMillis DESC")
    fun observeAllOrders(): Flow<List<CustomerOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: CustomerOrderEntity): Long

    @Query("UPDATE customer_orders SET status = :status WHERE id = :id")
    suspend fun updateOrderStatus(id: Long, status: String)

    @Query("DELETE FROM customer_orders WHERE id = :id")
    suspend fun deleteOrderById(id: Long)
}
