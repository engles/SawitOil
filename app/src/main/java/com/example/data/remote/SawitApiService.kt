package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.AppNotification
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.OrderReport
import com.example.data.model.PosPriceMode
import com.example.data.model.PosSaleRequest
import com.example.data.model.PosSaleResponse
import com.example.data.model.Product
import com.example.data.model.Setoran
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class SawitApiService(
    initialBaseUrl: String = DEFAULT_BASE_URL
) {
    @Volatile
    var baseUrl: String = sanitizeUrl(initialBaseUrl)
        private set

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun updateBaseUrl(newUrl: String) {
        baseUrl = sanitizeUrl(newUrl)
    }

    suspend fun fetchOrders(status: String = "semua"): List<Order> = withContext(Dispatchers.IO) {
        val encodedStatus = URLEncoder.encode(status, "UTF-8")
        val req = Request.Builder()
            .url("$baseUrl/api/orders?status=$encodedStatus")
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal memuat orderan (${res.code})")
            }
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(Order.fromJson(it)) }
                }
            }
        }
    }

    suspend fun createOrder(
        customerName: String,
        storeName: String,
        phone: String,
        address: String,
        paymentMethod: String,
        notes: String,
        items: List<OrderItem>,
        totalLiters: Double,
        totalAmount: Int,
        totalBuyAmount: Int
    ): Order = withContext(Dispatchers.IO) {
        val itemsArray = JSONArray().apply {
            items.forEach { item ->
                put(
                    JSONObject()
                        .put("product_id", item.productId)
                        .put("product_name", item.productName)
                        .put("qty", item.qty)
                        .put("unit_price", item.unitPrice)
                        .put("unit_buy_price", item.unitBuyPrice)
                        .put("liters_per_unit", item.litersPerUnit)
                        .put("subtotal", item.subtotal)
                        .put("buy_subtotal", item.buySubtotal)
                )
            }
        }
        val payload = JSONObject()
            .put("customer_name", customerName)
            .put("store_name", storeName)
            .put("phone", phone)
            .put("address", address)
            .put("payment_method", paymentMethod)
            .put("notes", notes)
            .put("total_liters", totalLiters)
            .put("total_amount", totalAmount)
            .put("total_buy_amount", totalBuyAmount)
            .put("items", itemsArray)
            .toString()

        val req = Request.Builder()
            .url("$baseUrl/api/orders")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (res.code != 201 && !res.isSuccessful) {
                throw IllegalStateException("Gagal membuat order (${res.code})")
            }
            val obj = runCatching { JSONObject(body) }.getOrNull()
            if (obj != null && (obj.has("order_code") || obj.has("id"))) {
                Order.fromJson(obj)
            } else {
                Order(
                    id = 0,
                    orderCode = obj?.optString("order_code")?.takeIf { it.isNotBlank() } ?: "ORD-BARU",
                    customerName = customerName,
                    storeName = storeName,
                    phone = phone,
                    address = address,
                    paymentMethod = paymentMethod,
                    notes = notes,
                    totalLiters = totalLiters,
                    totalAmount = totalAmount,
                    totalBuyAmount = totalBuyAmount,
                    status = "baru",
                    createdAt = "",
                    items = items
                )
            }
        }
    }

    suspend fun updateOrderStatus(orderId: Int, newStatus: String): Order = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("status", newStatus).toString()
        val req = Request.Builder()
            .url("$baseUrl/api/orders/$orderId/status")
            .patch(payload.toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal memperbarui status order")
            }
            Order.fromJson(JSONObject(body))
        }
    }

    suspend fun deleteOrder(orderId: Int) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/orders/$orderId")
            .delete()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal menghapus order")
            }
        }
    }

    suspend fun deleteAllOrders() = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/orders")
            .delete()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal menghapus semua order")
            }
        }
    }

    suspend fun fetchReports(period: String = "semua"): OrderReport = withContext(Dispatchers.IO) {
        val encodedPeriod = URLEncoder.encode(period, "UTF-8")
        val req = Request.Builder()
            .url("$baseUrl/api/reports?period=$encodedPeriod")
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal memuat laporan orderan")
            }
            OrderReport.fromJson(JSONObject(body))
        }
    }

    suspend fun fetchSetoran(): List<Setoran> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/setoran")
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal memuat riwayat setoran")
            }
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(Setoran.fromJson(it)) }
                }
            }
        }
    }

    suspend fun createSetoran(
        amount: Int,
        method: String,
        depositorName: String,
        depositDate: String,
        referenceNo: String = "",
        notes: String = ""
    ): Setoran = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("amount", amount)
            .put("method", method)
            .put("depositor_name", depositorName)
            .put("deposit_date", depositDate)
            .put("reference_no", referenceNo)
            .put("notes", notes)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/api/setoran")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (res.code != 201 && !res.isSuccessful) {
                throw IllegalStateException("Gagal menyimpan setoran")
            }
            Setoran.fromJson(JSONObject(body))
        }
    }

    suspend fun verifySetoran(setoranId: Int): Setoran = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/setoran/$setoranId/verify")
            .patch("{}".toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal memverifikasi setoran")
            }
            Setoran.fromJson(JSONObject(body))
        }
    }

    suspend fun deleteSetoran(setoranId: Int) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/setoran/$setoranId")
            .delete()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal menghapus data setoran")
            }
        }
    }

    suspend fun clearAllSetoran() = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/setoran")
            .delete()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal membersihkan semua setoran")
            }
        }
    }

    suspend fun fetchProducts(): List<Product> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/products")
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal memuat daftar produk")
            }
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(Product.fromJson(it)) }
                }
            }
        }
    }

    suspend fun createProduct(
        name: String,
        variant: String,
        liters: Double,
        buyPrice: Int,
        price: Int,
        stock: Int,
        category: String,
        sku: String = ""
    ): Product = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("sku", sku)
            .put("name", name)
            .put("variant", variant)
            .put("liters", liters)
            .put("buy_price", buyPrice)
            .put("price", price)
            .put("stock", stock)
            .put("category", category)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/api/products")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (res.code != 201 && !res.isSuccessful) {
                throw IllegalStateException("Gagal menambahkan produk")
            }
            Product.fromJson(JSONObject(body))
        }
    }

    suspend fun updateProduct(
        productId: Int,
        name: String,
        variant: String,
        liters: Double,
        buyPrice: Int,
        price: Int,
        stock: Int,
        category: String,
        sku: String = ""
    ): Product = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("sku", sku)
            .put("name", name)
            .put("variant", variant)
            .put("liters", liters)
            .put("buy_price", buyPrice)
            .put("price", price)
            .put("stock", stock)
            .put("category", category)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/api/products/$productId")
            .patch(payload.toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal memperbarui produk")
            }
            Product.fromJson(JSONObject(body))
        }
    }

    suspend fun deleteProduct(productId: Int) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/products/$productId")
            .delete()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal menghapus produk")
            }
        }
    }

    suspend fun deleteAllProducts() = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/products")
            .delete()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal menghapus semua produk")
            }
        }
    }

    suspend fun fetchNotifications(): List<AppNotification> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/notifications")
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Gagal memuat notifikasi")
            }
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(AppNotification.fromJson(it)) }
                }
            }
        }
    }

    suspend fun markNotificationRead(notificationId: Int) = withContext(Dispatchers.IO) {
        val patchReq = Request.Builder()
            .url("$baseUrl/api/notifications/$notificationId/read")
            .patch("{}".toRequestBody(jsonMediaType))
            .build()
        client.newCall(patchReq).execute().use { res ->
            if (res.isSuccessful) return@withContext
            if (res.code == 404 || res.code == 405) {
                val postReq = Request.Builder()
                    .url("$baseUrl/api/notifications/$notificationId/read")
                    .post("{}".toRequestBody(jsonMediaType))
                    .build()
                client.newCall(postReq).execute().close()
            }
        }
    }

    suspend fun markAllNotificationsRead() = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/notifications/read-all")
            .patch("{}".toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().close()
    }

    suspend fun addPosSale(
        request: PosSaleRequest,
        apiKey: String = ""
    ): PosSaleResponse = withContext(Dispatchers.IO) {
        val itemsArray = JSONArray().apply {
            request.items.forEach { item ->
                val obj = JSONObject()
                    .put("qty", item.qty)
                    .put("harga_jual_standard", item.hargaJualStandard)
                if (item.kodeBarang.isNotBlank()) {
                    obj.put("kode_barang", item.kodeBarang.trim().uppercase())
                }
                if (item.namaBarang.isNotBlank()) {
                    obj.put("nama_barang", item.namaBarang.trim())
                }
                if (item.feePerUnit != null) {
                    obj.put("fee_per_unit", item.feePerUnit)
                }
                when (item.priceMode) {
                    PosPriceMode.PER_UNIT -> obj.put("harga_jual_lapangan", item.lapanganInputValue)
                    PosPriceMode.TOTAL_ITEM -> obj.put("harga_lapangan_total", item.lapanganInputValue)
                }
                put(obj)
            }
        }

        val payload = JSONObject()
            .put("nama_toko", request.namaToko.trim())
            .put("user_at", request.userAt.trim().ifEmpty { "API-Sales" })
            .put("payment_method", request.paymentMethod.trim().ifEmpty { "Tunai" })
            .put("items", itemsArray)

        if (request.tanggal.isNotBlank()) {
            payload.put("tanggal", request.tanggal.trim())
        }
        if (request.noTrx.isNotBlank()) {
            payload.put("no_trx", request.noTrx.trim())
        }
        if (request.phone.isNotBlank()) {
            payload.put("phone", request.phone.trim())
        }
        if (request.address.isNotBlank()) {
            payload.put("address", request.address.trim())
        }
        if (request.notes.isNotBlank()) {
            payload.put("notes", request.notes.trim())
        }

        val reqBuilder = Request.Builder()
            .url("$baseUrl/api/sales/add")
            .post(payload.toString().toRequestBody(jsonMediaType))

        val cleanKey = apiKey.trim()
        if (cleanKey.isNotEmpty()) {
            reqBuilder.addHeader("X-API-KEY", cleanKey)
        }

        client.newCall(reqBuilder.build()).execute().use { res ->
            val body = res.body?.string().orEmpty()
            val parsedObj = runCatching { JSONObject(body) }.getOrNull()
            if (res.code != 201 && !res.isSuccessful) {
                val serverMessage = parsedObj?.optString("message")?.takeIf { it.isNotBlank() }
                throw IllegalStateException(
                    serverMessage ?: "Gagal menyimpan transaksi POS (${res.code})"
                )
            }
            if (parsedObj == null) {
                throw IllegalStateException("Respons server POS tidak valid")
            }
            if (parsedObj.optString("status") == "error") {
                throw IllegalStateException(
                    parsedObj.optString("message").ifBlank { "Gagal menyimpan transaksi POS" }
                )
            }
            PosSaleResponse.fromJson(parsedObj)
        }
    }

    companion object {
        val DEFAULT_BASE_URL: String = BuildConfig.DEFAULT_API_BASE_URL

        fun sanitizeUrl(raw: String): String {
            val trimmed = raw.trim().replace(Regex("/+$"), "")
            return trimmed.ifEmpty { DEFAULT_BASE_URL }
        }
    }
}
