package com.example.instantspot.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    // Vercel Cloud Proxy
    const val PROXY_BASE_URL = "https://server-contents.vercel.app/"
    
    // We no longer need these in the client
    // const API_KEY = "AIzaSy..."

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(PROXY_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    // ── Proxy-Backed Services ────────────────────────────────────────────────
    val placesService: GoogleApiService by lazy {
        retrofit.create(GoogleApiService::class.java)
    }

    val routesService: GoogleApiService by lazy {
        retrofit.create(GoogleApiService::class.java)
    }

    val weatherService: OpenWeatherMapService by lazy {
        retrofit.create(OpenWeatherMapService::class.java)
    }

    val roadsService: GoogleRoadsService by lazy {
        retrofit.create(GoogleRoadsService::class.java)
    }
}
