package com.suhaas.pratinitya.di

import com.suhaas.pratinitya.audio.AndroidFeedbackManager
import com.suhaas.pratinitya.audio.FeedbackManager
import com.suhaas.pratinitya.domain.time.ClockProvider
import com.suhaas.pratinitya.domain.time.SystemClockProvider
import com.suhaas.pratinitya.notification.AlarmReminderScheduler
import com.suhaas.pratinitya.notification.AndroidFocusTimerController
import com.suhaas.pratinitya.notification.FocusTimerController
import com.suhaas.pratinitya.notification.ReminderScheduler
import com.suhaas.pratinitya.widget.AndroidWidgetUpdater
import com.suhaas.pratinitya.widget.WidgetUpdater
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindClockProvider(impl: SystemClockProvider): ClockProvider

    @Binds
    @Singleton
    abstract fun bindReminderScheduler(impl: AlarmReminderScheduler): ReminderScheduler

    @Binds
    @Singleton
    abstract fun bindFocusTimerController(impl: AndroidFocusTimerController): FocusTimerController

    @Binds
    @Singleton
    abstract fun bindFeedbackManager(impl: AndroidFeedbackManager): FeedbackManager

    @Binds
    @Singleton
    abstract fun bindWidgetUpdater(impl: AndroidWidgetUpdater): WidgetUpdater
}
