package com.truewave.callerid.di

import android.content.Context
import androidx.room.Room
import com.truewave.callerid.data.local.*
import com.truewave.callerid.security.CryptoManager
import com.truewave.callerid.security.KeystoreCryptoManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityModule {
    @Binds
    @Singleton
    abstract fun bindCryptoManager(impl: KeystoreCryptoManager): CryptoManager
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
        prettyPrint = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(2000, TimeUnit.MILLISECONDS)
        .readTimeout(3000, TimeUnit.MILLISECONDS)
        .writeTimeout(2000, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TrueWaveDatabase =
        Room.databaseBuilder(context, TrueWaveDatabase::class.java, "truewave.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides fun provideCallerCacheDao(db: TrueWaveDatabase): CallerCacheDao = db.callerCacheDao()
    @Provides fun provideCustomTagDao(db: TrueWaveDatabase): CustomTagDao = db.customTagDao()
    @Provides fun provideBlockRuleDao(db: TrueWaveDatabase): BlockRuleDao = db.blockRuleDao()
    @Provides fun provideCallInsightDao(db: TrueWaveDatabase): CallInsightDao = db.callInsightDao()
    @Provides fun provideSearchHistoryDao(db: TrueWaveDatabase): SearchHistoryDao = db.searchHistoryDao()
}
