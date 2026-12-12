package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

data class OrderItem(
    val id: Int,
    val productId: Int,
    val productName: String,
    val qty: Int,
    val unitPrice: Int,
    val unitBuyPrice: Int,
    val litersPerUnit: Double,
    val subtotal: Int,
    val buySubtotal: Int
) {
    companion object {
        fun fromJson(json: JSONObject): OrderItem {
            val unitPrice = json.optInt("unit_price", 0)
            val subtotal = json.optInt("subtotal", 0)
            return OrderItem(
                id = json.optInt("id", 0),
                productId = json.optInt("product_id", 0),
                productName = json.optString("product_name", ""),
                qty = json.optInt("qty", 0),
                unitPrice = unitPrice,
                unitBuyPrice = if (json.has("unit_buy_price") && !json.isNull("unit_buy_price")) {
                    json.optInt("unit_buy_price", unitPrice)
                } else unitPrice,
                litersPerUnit = json.optDouble("liters_per_unit", 0.0),
                subtotal = subtotal,
                buySubtotal = if (json.has("buy_subtotal") && !json.isNull("buy_subtotal")) {
                    json.optInt("buy_subtotal", subtotal)
                } else subtotal
            )
        }
    }
}

data class Order(
    val id: Int,
    val orderCode: String,
    val customerName: String,
    val storeName: String,
    val phone: String,
    val address: String,
    val paymentMethod: String,
    val notes: String,
    val totalLiters: Double,
    val totalAmount: Int,
    val totalBuyAmount: Int,
    val status: String,
    val createdAt: String,
    val items: List<OrderItem>
) {
    companion object {
        fun fromJson(json: JSONObject): Order {
            val totalAmount = json.optInt("total_amount", 0)
            val rawItems = json.optJSONArray("items") ?: JSONArray()
            val parsedItems = buildList {
                for (i in 0 until rawItems.length()) {
                    rawItems.optJSONObject(i)?.let { add(OrderItem.fromJson(it)) }
                }
            }
            return Order(
                id = json.optInt("id", 0),
                orderCode = json.optString("order_code", ""),
                customerName = json.optString("customer_name", ""),
                storeName = json.optString("store_name", ""),
                phone = json.optString("phone", ""),
                address = json.optString("address", ""),
                paymentMethod = json.optString("payment_method", "COD"),
                notes = json.optString("notes", ""),
                totalLiters = json.optDouble("total_liters", 0.0),
                totalAmount = totalAmount,
                totalBuyAmount = if (json.has("total_buy_amount") && !json.isNull("total_buy_amount")) {
                    json.optInt("total_buy_amount", totalAmount)
                } else totalAmount,
                status = json.optString("status", "baru"),
                createdAt = json.optString("created_at", ""),
                items = parsedItems
            )
        }
    }
}

data class PaymentBreakdown(
    val method: String,
    val amount: Int
) {
    companion object {
        fun fromJson(json: JSONObject): PaymentBreakdown = PaymentBreakdown(
            method = json.optString("method", ""),
            amount = json.optInt("amount", 0)
        )
    }
}

data class OrderReport(
    val period: String,
    val totalOrders: Int,
    val totalRevenue: Int,
    val totalBuyAmount: Int,
    val totalLiters: Double,
    val completedRevenue: Int,
    val completedBuyAmount: Int,
    val completedProfit: Int,
    val belumDisetor: Int,
    val totalSetoranVerified: Int,
    val totalSetoranPending: Int,
    val paymentBreakdown: List<PaymentBreakdown>
) {
    companion object {
        fun fromJson(json: JSONObject): OrderReport {
            val completedRev = json.optInt("completed_revenue", 0)
            val completedBuy = json.optInt("completed_buy_amount", 0)
            val rawBreakdown = json.optJSONArray("payment_breakdown") ?: JSONArray()
            val breakdown = buildList {
                for (i in 0 until rawBreakdown.length()) {
                    rawBreakdown.optJSONObject(i)?.let { add(PaymentBreakdown.fromJson(it)) }
                }
            }
            return OrderReport(
                period = json.optString("period", "semua"),
                totalOrders = json.optInt("total_orders", 0),
                totalRevenue = json.optInt("total_revenue", 0),
                totalBuyAmount = json.optInt("total_buy_amount", 0),
                totalLiters = json.optDouble("total_liters", 0.0),
                completedRevenue = completedRev,
                completedBuyAmount = completedBuy,
                completedProfit = if (json.has("completed_profit") && !json.isNull("completed_profit")) {
                    json.optInt("completed_profit", completedRev - completedBuy)
                } else (completedRev - completedBuy),
                belumDisetor = json.optInt("belum_disetor", 0),
                totalSetoranVerified = json.optInt("total_setoran_verified", 0),
                totalSetoranPending = json.optInt("total_setoran_pending", 0),
                paymentBreakdown = breakdown
            )
        }
    }
}

data class Setoran(
    val id: Int,
    val depositCode: String,
    val depositDate: String,
    val amount: Int,
    val method: String,
    val depositorName: String,
    val referenceNo: String,
    val notes: String,
    val status: String,
    val createdAt: String
) {
    companion object {
        fun fromJson(json: JSONObject): Setoran = Setoran(
            id = json.optInt("id", 0),
            depositCode = json.optString("deposit_code", ""),
            depositDate = json.optString("deposit_date", ""),
            amount = json.optInt("amount", 0),
            method = json.optString("method", "Tunai"),
            depositorName = json.optString("depositor_name", ""),
            referenceNo = json.optString("reference_no", ""),
            notes = json.optString("notes", ""),
            status = json.optString("status", "menunggu"),
            createdAt = json.optString("created_at", "")
        )
    }
}

data class Product(
    val id: Int,
    val sku: String,
    val name: String,
    val variant: String,
    val liters: Double,
    val buyPrice: Int,
    val price: Int,
    val stock: Int,
    val category: String
) {
    companion object {
        fun fromJson(json: JSONObject): Product {
            val sellPrice = json.optInt("price", 0)
            return Product(
                id = json.optInt("id", 0),
                sku = json.optString("sku", ""),
                name = json.optString("name", ""),
                variant = json.optString("variant", ""),
                liters = json.optDouble("liters", 0.0),
                buyPrice = if (json.has("buy_price") && !json.isNull("buy_price")) {
                    json.optInt("buy_price", sellPrice)
                } else sellPrice,
                price = sellPrice,
                stock = json.optInt("stock", 0),
                category = json.optString("category", "Eceran")
            )
        }
    }
}

data class AppNotification(
    val id: Int,
    val title: String,
    val message: String,
    val type: String,
    val refCode: String,
    val isRead: Boolean,
    val createdAt: String
) {
    companion object {
        fun fromJson(json: JSONObject): AppNotification {
            val readBool = json.optBoolean("is_read", false)
            val readInt = json.optInt("is_read", 0) == 1
            return AppNotification(
                id = json.optInt("id", 0),
                title = json.optString("title", ""),
                message = json.optString("message", ""),
                type = json.optString("type", "order_baru"),
                refCode = json.optString("ref_code", ""),
                isRead = readBool || readInt,
                createdAt = json.optString("created_at", "")
            )
        }
    }
}

enum class PosPriceMode {
    PER_UNIT,
    TOTAL_ITEM
}

data class PosSaleItemRequest(
    val kodeBarang: String,
    val namaBarang: String,
    val qty: Int,
    val hargaJualStandard: Int,
    val feePerUnit: Int? = null,
    val priceMode: PosPriceMode = PosPriceMode.PER_UNIT,
    val lapanganInputValue: Int
) {
    val totalStandard: Int
        get() = hargaJualStandard * qty

    val totalLapangan: Int
        get() = when (priceMode) {
            PosPriceMode.PER_UNIT -> lapanganInputValue * qty
            PosPriceMode.TOTAL_ITEM -> lapanganInputValue
        }

    val unitLapangan: Int
        get() = when {
            qty <= 0 -> 0
            priceMode == PosPriceMode.PER_UNIT -> lapanganInputValue
            else -> kotlin.math.round(lapanganInputValue.toDouble() / qty).toInt()
        }

    val selisih: Int
        get() = totalLapangan - totalStandard
}

data class PosSaleRequest(
    val namaToko: String,
    val tanggal: String,
    val userAt: String,
    val noTrx: String = "",
    val phone: String = "",
    val address: String = "",
    val paymentMethod: String = "Tunai",
    val notes: String = "",
    val items: List<PosSaleItemRequest>
)

data class PosSaleResponseItem(
    val saleId: Int,
    val kodeBarang: String,
    val namaBarang: String,
    val qty: Int,
    val hargaJualStandard: Int,
    val hargaJualLapangan: Int,
    val hargaLapangan: Int,
    val hargaJualTotal: Int,
    val selisih: Int,
    val feeBase: Int,
    val feeNet: Int
) {
    companion object {
        fun fromJson(json: JSONObject): PosSaleResponseItem = PosSaleResponseItem(
            saleId = json.optInt("sale_id", 0),
            kodeBarang = json.optString("kode_barang", ""),
            namaBarang = json.optString("nama_barang", ""),
            qty = json.optInt("qty", 0),
            hargaJualStandard = json.optInt("harga_jual_standard", 0),
            hargaJualLapangan = json.optInt("harga_jual_lapangan", 0),
            hargaLapangan = json.optInt("harga_lapangan", 0),
            hargaJualTotal = json.optInt("harga_jual_total", 0),
            selisih = json.optInt("selisih", 0),
            feeBase = json.optInt("fee_base", 0),
            feeNet = json.optInt("fee_net", 0)
        )
    }
}

data class PosSaleResponse(
    val status: String,
    val message: String,
    val noTrx: String,
    val orderId: Int,
    val orderStatus: String,
    val totalHargaLapangan: Int,
    val items: List<PosSaleResponseItem>
) {
    companion object {
        fun fromJson(json: JSONObject): PosSaleResponse {
            val rawItems = json.optJSONArray("items") ?: JSONArray()
            val parsedItems = buildList {
                for (i in 0 until rawItems.length()) {
                    rawItems.optJSONObject(i)?.let { add(PosSaleResponseItem.fromJson(it)) }
                }
            }
            return PosSaleResponse(
                status = json.optString("status", "success"),
                message = json.optString("message", ""),
                noTrx = json.optString("no_trx", ""),
                orderId = json.optInt("order_id", 0),
                orderStatus = json.optString("order_status", "selesai"),
                totalHargaLapangan = json.optInt("total_harga_lapangan", 0),
                items = parsedItems
            )
        }
    }
}
