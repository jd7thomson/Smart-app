package com.tsj.smart_app.executor

import android.app.AlarmManager
import android.content.ContentResolver
import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ExecutorModule {

    @Binds abstract fun bindExecutor(impl: ExecutorImpl): Executor

    companion object {
        @Provides
        fun provideContentResolver(@ApplicationContext ctx: Context): ContentResolver = ctx.contentResolver

        @Provides
        fun provideAlarmManager(@ApplicationContext ctx: Context): AlarmManager =
            ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        @Provides
        fun provideDefaultCalendarId(): Long = 1L
        // ↑ Plan 1B uses the device's primary calendar (id=1). A future task
        // can let the user pick from CalendarContract.Calendars in Settings.
    }
}
