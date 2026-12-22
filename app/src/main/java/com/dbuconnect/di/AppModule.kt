package com.dbuconnect.di

import android.content.Context
import android.util.Log
import androidx.room.Room
import com.dbuconnect.data.api.DBUApiService
import com.dbuconnect.data.api.MockApiService
import com.dbuconnect.data.api.SupabaseApiService
import com.dbuconnect.data.api.SupabaseAuthResponse
import com.dbuconnect.data.api.SupabaseConfig
import com.dbuconnect.data.api.SupabaseRestApi
import com.dbuconnect.data.datastore.AppDataStore
import com.dbuconnect.data.db.*
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): DBUDatabase {
        return Room.databaseBuilder(
            context,
            DBUDatabase::class.java,
            "dbu_connect_db"
        )
            // Issue #23: Use explicit migrations instead of destructive fallback
            .addMigrations(
                DBUDatabase.MIGRATION_1_2,
                DBUDatabase.MIGRATION_2_3,
                DBUDatabase.MIGRATION_3_4,
                DBUDatabase.MIGRATION_4_5,
                DBUDatabase.MIGRATION_5_6,
                DBUDatabase.MIGRATION_6_7,
                DBUDatabase.MIGRATION_7_8,
                DBUDatabase.MIGRATION_8_9,
                DBUDatabase.MIGRATION_9_10,
                DBUDatabase.MIGRATION_10_11,
                DBUDatabase.MIGRATION_11_12
            )
            .build()
    }

    @Provides
    fun provideUserDao(db: DBUDatabase): UserDao = db.userDao()

    @Provides
    fun provideProfileCardDao(db: DBUDatabase): ProfileCardDao = db.profileCardDao()

    @Provides
    fun provideMatchDao(db: DBUDatabase): MatchDao = db.matchDao()

    @Provides
    fun provideMessageDao(db: DBUDatabase): MessageDao = db.messageDao()

    @Provides
    fun provideEventDao(db: DBUDatabase): EventDao = db.eventDao()

    @Provides
    fun provideNotificationDao(db: DBUDatabase): NotificationDao = db.notificationDao()

    @Provides
    fun provideStudyGroupDao(db: DBUDatabase): StudyGroupDao = db.studyGroupDao()

    @Provides
    fun provideStudyGroupInviteDao(db: DBUDatabase): StudyGroupInviteDao = db.studyGroupInviteDao()

    @Provides
    fun provideStudyGroupMessageDao(db: DBUDatabase): StudyGroupMessageDao = db.studyGroupMessageDao()

    @Provides
    fun provideFriendRequestDao(db: DBUDatabase): FriendRequestDao = db.friendRequestDao()

    @Provides
    @Singleton
    fun provideSupabaseOkHttpClient(dataStore: AppDataStore): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val refreshLock = Any()
        val refreshClient = OkHttpClient.Builder().build()
        val gson = Gson()

        val authenticator = Authenticator { _, response ->
            if (!SupabaseConfig.isConfigured || responseCount(response) >= 2) {
                return@Authenticator null
            }
            val path = response.request.url.encodedPath
            if (path.startsWith("/auth/v1/")) {
                return@Authenticator null
            }

            synchronized(refreshLock) {
                val requestToken = response.request.header("Authorization")
                    ?.removePrefix("Bearer ")
                    ?.trim()
                val latestToken = runBlocking { dataStore.authToken.first() }
                if (!latestToken.isNullOrBlank() && latestToken != requestToken) {
                    return@synchronized response.request.newBuilder()
                        .header("Authorization", "Bearer $latestToken")
                        .build()
                }

                val storedRefreshToken = runBlocking { dataStore.refreshToken.first() }
                if (storedRefreshToken.isNullOrBlank()) {
                    Log.w("DBU_CONNECT", "401 received with no refresh token stored; please sign in again.")
                    return@synchronized null
                }

                val payload = gson.toJson(mapOf("refresh_token" to storedRefreshToken))
                    .toRequestBody("application/json; charset=utf-8".toMediaType())
                val refreshRequest = Request.Builder()
                    .url("${SupabaseConfig.url}/auth/v1/token?grant_type=refresh_token")
                    .post(payload)
                    .addHeader("apikey", SupabaseConfig.anonKey)
                    .addHeader("Content-Type", "application/json")
                    .build()

                return@synchronized runCatching {
                    refreshClient.newCall(refreshRequest).execute().use { refreshResponse ->
                        if (!refreshResponse.isSuccessful) {
                            Log.w("DBU_CONNECT", "Supabase token refresh failed (${refreshResponse.code}); please sign in again.")
                            return@use null
                        }
                        val bodyText = refreshResponse.body?.string().orEmpty()
                        val refreshed = gson.fromJson(bodyText, SupabaseAuthResponse::class.java)
                        val newAccess = refreshed?.accessToken
                        if (newAccess.isNullOrBlank()) {
                            return@use null
                        }
                        runBlocking {
                            dataStore.setAuthToken(newAccess)
                            refreshed.refreshToken?.let { dataStore.setRefreshToken(it) }
                        }
                        response.request.newBuilder()
                            .header("Authorization", "Bearer $newAccess")
                            .build()
                    }
                }.getOrElse { error ->
                    Log.w("DBU_CONNECT", "Supabase token refresh error: ${error.message}")
                    null
                }
            }
        }

        return OkHttpClient.Builder()
            .authenticator(authenticator)
            .addInterceptor { chain ->
                val token = runBlocking {
                    dataStore.authToken.first()
                }
                val bearer = token ?: SupabaseConfig.anonKey
                val request = chain.request().newBuilder()
                    .addHeader("apikey", SupabaseConfig.anonKey)
                    .addHeader("Authorization", "Bearer $bearer")
                    .build()
                val response = chain.proceed(request)
                if (!response.isSuccessful && !request.url.encodedPath.startsWith("/auth/v1/")) {
                    val snippet = runCatching { response.peekBody(1024).string() }.getOrNull().orEmpty()
                    Log.w("DBU_CONNECT", "Supabase HTTP ${response.code} ${request.url.encodedPath}: $snippet")
                }
                response
            }
            .addInterceptor(logging)
            .build()
    }

    private fun responseCount(response: Response): Int {
        var result = 1
        var prior = response.priorResponse
        while (prior != null) {
            result++
            prior = prior.priorResponse
        }
        return result
    }

    @Provides
    @Singleton
    fun provideSupabaseRestApi(client: OkHttpClient): SupabaseRestApi {
        val baseUrl = if (SupabaseConfig.isConfigured) SupabaseConfig.url else "https://example.supabase.co"
        return Retrofit.Builder()
            .baseUrl("$baseUrl/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SupabaseRestApi::class.java)
    }

    @Provides
    @Singleton
    fun provideApiService(
        mockApiService: MockApiService,
        supabaseApiService: Provider<SupabaseApiService>
    ): DBUApiService {
        return if (SupabaseConfig.isConfigured) supabaseApiService.get() else mockApiService
    }
}
