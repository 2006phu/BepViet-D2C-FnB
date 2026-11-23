package com.tdtu.d2cfnb.data.remote

import com.tdtu.d2cfnb.data.model.*
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit

interface ApiService {
    @GET("api/health")
    suspend fun health(): Map<String, Any>

    @GET("api/store")
    suspend fun getStore(): StoreResponse

    @PATCH("api/store/status")
    suspend fun updateStoreStatus(@Body req: StoreStatusUpdateRequest): StoreResponse

    @PUT("api/store/schedules/regular")
    suspend fun updateRegularSchedules(@Body req: RegularScheduleUpdateRequest): StoreResponse

    @POST("api/store/schedules/custom")
    suspend fun addCustomSchedule(@Body req: CustomScheduleCreateRequest): StoreResponse

    @DELETE("api/store/schedules/custom/{id}")
    suspend fun deleteCustomSchedule(@Path("id") id: String): StoreResponse

    @GET("api/menu")
    suspend fun getMenu(): MenuResponse

    @POST("api/categories")
    suspend fun createCategory(@Body req: CreateCategoryRequest): MenuResponse

    @POST("api/dishes")
    suspend fun createDish(@Body req: CreateDishRequest): Map<String, Any>

    @PATCH("api/dishes/{id}")
    suspend fun updateDish(@Path("id") id: String, @Body req: UpdateDishRequest): MenuResponse

    @POST("api/dishes/{id}/option-groups")
    suspend fun addOptionGroup(@Path("id") id: String, @Body req: CreateOptionGroupRequest): MenuResponse

    @GET("api/vouchers")
    suspend fun getVouchers(): VouchersResponse

    @POST("api/vouchers")
    suspend fun createVoucher(@Body req: CreateVoucherRequest): Map<String, Any>

    @PATCH("api/vouchers/{id}")
    suspend fun updateVoucher(@Path("id") id: String, @Body req: UpdateVoucherRequest): Map<String, Any>

    @POST("api/vouchers/validate")
    suspend fun validateVoucher(@Body req: ValidateVoucherRequest): Response<VoucherValidateResponse>

    @POST("api/shipping/quote")
    suspend fun quoteShipping(@Body req: ShippingQuoteRequest): ShippingQuoteResponse

    @GET("api/orders")
    suspend fun getOrders(): OrdersResponse

    @GET("api/orders/{id}")
    suspend fun getOrder(@Path("id") id: String): OrderResponse

    @POST("api/orders")
    suspend fun createOrder(@Body req: CreateOrderRequest): Response<OrderResponse>

    @POST("api/orders/{id}/confirm")
    suspend fun confirmOrder(@Path("id") id: String): OrderResponse

    @POST("api/orders/{id}/reject")
    suspend fun rejectOrder(@Path("id") id: String, @Body req: RejectOrderRequest): OrderResponse

    @POST("api/orders/{id}/call-shipper")
    suspend fun callShipper(@Path("id") id: String, @Body req: CallShipperRequest): Map<String, Any>

    @POST("api/orders/{id}/shipping/advance")
    suspend fun advanceShipping(@Path("id") id: String, @Body req: AdvanceShippingRequest): OrderResponse

    @PATCH("api/orders/{id}/simulate-delay")
    suspend fun simulateDelay(@Path("id") id: String, @Body req: SimulateDelayRequest): OrderResponse

    @POST("api/orders/{id}/review")
    suspend fun submitReview(@Path("id") id: String, @Body req: SubmitReviewRequest): OrderResponse

    @POST("api/orders/{id}/reorder")
    suspend fun reorder(@Path("id") id: String): ReorderResponse
}

object ApiClientFactory {
    fun create(baseUrl: String): ApiService {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()

        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
