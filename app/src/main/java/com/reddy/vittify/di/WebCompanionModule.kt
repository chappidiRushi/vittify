package com.reddy.vittify.di

import com.reddy.vittify.data.webcompanion.AppWebCompanionGateway
import com.reddy.vittify.data.webcompanion.AppWebCompanionQrScanner
import com.reddy.vittify.webcompanion.contract.WebCompanionGateway
import com.reddy.vittify.webcompanion.contract.WebCompanionQrScanner
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WebCompanionModule {

    @Binds
    @Singleton
    abstract fun bindWebCompanionGateway(impl: AppWebCompanionGateway): WebCompanionGateway

    @Binds
    @Singleton
    abstract fun bindWebCompanionQrScanner(impl: AppWebCompanionQrScanner): WebCompanionQrScanner
}
