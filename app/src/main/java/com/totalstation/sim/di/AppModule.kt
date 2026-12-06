package com.totalstation.sim.di

import android.content.Context
import androidx.room.Room
import com.totalstation.sim.data.*
import com.totalstation.sim.domain.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun database(@ApplicationContext context: Context): SurveyDatabase = Room.databaseBuilder(context,SurveyDatabase::class.java,"field-station.db").build()
    @Provides fun repository(impl: RoomSurveyRepository): SurveyRepository=impl
    @Provides fun settings(impl: DataStoreSettings): SettingsRepository=impl
    @Provides fun measurement()=MeasureTarget()
}
