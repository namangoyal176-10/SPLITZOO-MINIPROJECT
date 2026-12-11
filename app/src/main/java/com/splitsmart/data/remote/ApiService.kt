package com.splitsmart.data.remote

import com.splitsmart.data.model.Expense
import com.splitsmart.data.model.GroupMember
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

data class SyncRequest(
    val expenses: List<Expense>,
    val members: List<GroupMember>
)

data class SyncResponse(
    val success: Boolean,
    val expenses: List<Expense>,
    val members: List<GroupMember>
)

interface ApiService {
    @POST("api/sync")
    suspend fun pushSync(@Body request: SyncRequest): Response<SyncResponse>

    @GET("api/sync")
    suspend fun pullSync(): Response<SyncResponse>
}
