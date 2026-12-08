package com.seatatthetable.app.core.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    /** Demo data in memory, with a short fake delay so loading states show. Swap for a real backend here only. */
    @Provides
    @Singleton
    fun provideRepository(): AppRepository = FakeRepository(latencyMs = 450)
}
