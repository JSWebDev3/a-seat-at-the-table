package com.seatatthetable.app

import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.CommunityRepository
import com.seatatthetable.app.core.data.DataModule
import com.seatatthetable.app.core.data.DemoStore
import com.seatatthetable.app.core.data.FakeCommunityRepository
import com.seatatthetable.app.core.data.FakeRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Singleton

/**
 * Fresh demo data for every test, with no fake delay. Nothing is saved on the phone, so tests never
 * see data from a demo and never change it.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DataModule::class])
object TestDataModule {
    @Provides @Singleton
    fun provideFakeRepository(): FakeRepository = FakeRepository()

    @Provides
    fun provideRepository(fake: FakeRepository): AppRepository = fake

    @Provides @Singleton
    fun provideFakeCommunity(app: FakeRepository): FakeCommunityRepository = FakeCommunityRepository(app)

    @Provides
    fun provideCommunity(fake: FakeCommunityRepository): CommunityRepository = fake

    @Provides @Singleton
    fun provideStore(app: FakeRepository, community: FakeCommunityRepository): DemoStore = object : DemoStore {
        override val ready: StateFlow<Boolean> = MutableStateFlow(true)
        override fun start(scope: CoroutineScope) = Unit
        override suspend fun reset() {
            app.resetToDemo()
            community.resetToDemo()
        }
    }
}
