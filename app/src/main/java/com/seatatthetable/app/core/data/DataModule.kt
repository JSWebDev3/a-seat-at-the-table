package com.seatatthetable.app.core.data

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    /** Demo data in memory (saved on the phone by LocalStore), with a short fake delay so loading states show. Swap for a real backend here only. */
    @Provides
    @Singleton
    fun provideFakeRepository(): FakeRepository = FakeRepository(latencyMs = 450)

    @Provides
    fun provideRepository(fake: FakeRepository): AppRepository = fake

    /** Prayer places and carpools. Uses the main repository for the signed-in user and for updates. */
    @Provides
    @Singleton
    fun provideFakeCommunity(app: FakeRepository): FakeCommunityRepository = FakeCommunityRepository(app, latencyMs = 450)

    @Provides
    fun provideCommunity(fake: FakeCommunityRepository): CommunityRepository = fake

    /** Saves the demo data on the phone so it survives a restart. */
    @Provides
    fun provideStore(store: LocalStore): DemoStore = store
}
