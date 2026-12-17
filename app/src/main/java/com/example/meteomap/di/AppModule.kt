package com.example.meteomap.di

import com.example.meteomap.BuildConfig
import com.example.meteomap.data.auth.AuthSessionProvider
import com.example.meteomap.data.auth.FirebaseAuthSessionProvider
import com.example.meteomap.data.remote.AndroidConnectivityChecker
import com.example.meteomap.data.remote.AuthGuardInterceptor
import com.example.meteomap.data.remote.ConnectivityChecker
import com.example.meteomap.data.remote.MeteoApiService
import com.example.meteomap.data.repository.MeteoRepository
import com.example.meteomap.data.repository.MeteoRepositoryImpl
import com.google.firebase.auth.FirebaseAuth
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindingsModule {

    @Binds
    @Singleton
    abstract fun bindAuthSessionProvider(
        impl: FirebaseAuthSessionProvider
    ): AuthSessionProvider

    @Binds
    @Singleton
    abstract fun bindConnectivityChecker(
        impl: AndroidConnectivityChecker
    ): ConnectivityChecker

    @Binds
    @Singleton
    abstract fun bindMeteoRepository(
        impl: MeteoRepositoryImpl
    ): MeteoRepository
}

@Module
@InstallIn(SingletonComponent::class)
object AppProvidesModule {

    private const val METEO_BASE_URL = "https://api.meteo.lt/"

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        authGuardInterceptor: AuthGuardInterceptor
    ): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        return OkHttpClient.Builder()
            .addInterceptor(authGuardInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        json: Json
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl(METEO_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun provideMeteoApiService(retrofit: Retrofit): MeteoApiService {
        return retrofit.create(MeteoApiService::class.java)
    }
}
