package com.airob.robocontroller

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

data class Command(val command: String)


interface ApiService {
    @POST("/control") // Replace with your actual endpoint
    suspend fun sendCommand(@Body command: Command)

}

object RetrofitClient {
    private const val BASE_URL = "http://10.0.0.222:5000/"

    val apiService: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}