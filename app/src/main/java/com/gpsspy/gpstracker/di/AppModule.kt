// Copyright 2026 Max97k
// SPDX-License-Identifier: Apache-2.0
package com.gpsspy.gpstracker.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.gpsspy.gpstracker.data.database.AppDatabase
import com.gpsspy.gpstracker.data.database.LocationDao
import com.gpsspy.gpstracker.data.database.routine.RoutineAnalysisDao
import com.gpsspy.gpstracker.data.preferences.SettingsRepository
import com.gpsspy.gpstracker.service.GnssStatusManager
import com.gpsspy.gpstracker.update.AppUpdateRepository
import com.gpsspy.gpstracker.update.AppUpdateRepositoryImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .setDriver(AndroidSQLiteDriver())
            .addMigrations(AppDatabase.MIGRATION_2_3)
            .build()
    }

    @Provides
    @Singleton
    fun provideLocationDao(database: AppDatabase): LocationDao {
        return database.locationDao()
    }

    @Provides
    @Singleton
    fun provideRoutineAnalysisDao(database: AppDatabase): RoutineAnalysisDao {
        return database.routineAnalysisDao()
    }

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        return PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile(SettingsRepository.DATASTORE_NAME) }
        )
    }

    @Provides
    @Singleton
    fun provideSettingsRepository(dataStore: DataStore<Preferences>): SettingsRepository {
        return SettingsRepository(dataStore)
    }

    @Provides
    @Singleton
    fun provideGnssStatusManager(@ApplicationContext context: Context): GnssStatusManager {
        return GnssStatusManager(context)
    }

    @Provides
    @Singleton
    fun provideAppUpdateManager(@ApplicationContext context: Context): AppUpdateManager {
        return AppUpdateManagerFactory.create(context)
    }

    @Provides
    @Singleton
    fun provideAppUpdateRepository(appUpdateManager: AppUpdateManager): AppUpdateRepository {
        return AppUpdateRepositoryImpl(appUpdateManager)
    }
}



