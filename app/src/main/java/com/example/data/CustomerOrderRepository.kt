package com.example.data

import android.content.Context
import android.graphics.Bitmap
import com.example.media.FabricImageManager
import com.example.model.OrderStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CustomerOrderRepository(
    private val context: Context,
    private val dao: CustomerOrderDao
) {
    val orders: Flow<List<CustomerOrderEntity>> = dao.observeAllOrders()

    suspend fun saveOrder(
        customerName: String,
        phoneNumber: String,
        measurementsNotes: String,
        designTitle: String,
        designDescription: String,
        designTailorNotes: String,
        optionsSummary: String,
        deliveryDateMillis: Long,
        stitchingPrice: String,
        fabricBitmap: Bitmap?,
        designBitmap: Bitmap?
    ): Long {
        val fabricPath = fabricBitmap?.let {
            FabricImageManager.saveBitmapToInternalStorage(context, it, "fabric")
        }
        val designPath = designBitmap?.let {
            FabricImageManager.saveBitmapToInternalStorage(context, it, "design")
        }

        val entity = CustomerOrderEntity(
            customerName = customerName.trim(),
            phoneNumber = phoneNumber.trim(),
            measurementsNotes = measurementsNotes.trim(),
            designTitle = designTitle,
            designDescription = designDescription,
            designTailorNotes = designTailorNotes,
            optionsSummary = optionsSummary,
            deliveryDateMillis = deliveryDateMillis,
            stitchingPrice = stitchingPrice.trim(),
            fabricImagePath = fabricPath,
            designImagePath = designPath,
            status = OrderStatus.PENDING.name
        )
        return dao.insertOrder(entity)
    }

    suspend fun updateStatus(orderId: Long, status: OrderStatus) {
        dao.updateOrderStatus(orderId, status.name)
    }

    suspend fun deleteOrder(order: CustomerOrderEntity) = withContext(Dispatchers.IO) {
        dao.deleteOrderById(order.id)
        FabricImageManager.deleteStoredImage(order.fabricImagePath)
        FabricImageManager.deleteStoredImage(order.designImagePath)
    }
}
