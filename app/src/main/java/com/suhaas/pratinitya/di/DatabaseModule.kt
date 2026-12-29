package com.suhaas.pratinitya.di

import android.content.Context
import androidx.room.Room
import com.suhaas.pratinitya.data.local.DatabaseTransactionRunner
import com.suhaas.pratinitya.data.local.RoomTransactionRunner
import com.suhaas.pratinitya.data.local.PratinityaDatabase
import com.suhaas.pratinitya.data.local.dao.AreaDao
import com.suhaas.pratinitya.data.local.dao.AttachmentDao
import com.suhaas.pratinitya.data.local.dao.BackupDao
import com.suhaas.pratinitya.data.local.dao.ProjectDao
import com.suhaas.pratinitya.data.local.dao.ReminderDao
import com.suhaas.pratinitya.data.local.dao.SubtaskDao
import com.suhaas.pratinitya.data.local.dao.TagDao
import com.suhaas.pratinitya.data.local.dao.TaskDao
import com.suhaas.pratinitya.data.local.dao.TimeSessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): PratinityaDatabase {
        return Room.databaseBuilder(
            context,
            PratinityaDatabase::class.java,
            "pratinitya_db"
        )
            // Only allow destructive resets from pre-release v1/v2 schemas.
            // From v3 onward, schema changes require explicit Migration objects so user data is preserved.
            .fallbackToDestructiveMigrationFrom(1, 2)
            .addMigrations(
                PratinityaDatabase.MIGRATION_3_4,
                PratinityaDatabase.MIGRATION_4_5,
                PratinityaDatabase.MIGRATION_5_6,
                PratinityaDatabase.MIGRATION_6_7,
                PratinityaDatabase.MIGRATION_7_8
            )
            .build()
    }

    @Provides
    @Singleton
    fun provideTransactionRunner(database: PratinityaDatabase): DatabaseTransactionRunner =
        RoomTransactionRunner(database)

    @Provides
    @Singleton
    fun provideAreaDao(database: PratinityaDatabase): AreaDao = database.areaDao()

    @Provides
    @Singleton
    fun provideProjectDao(database: PratinityaDatabase): ProjectDao = database.projectDao()

    @Provides
    @Singleton
    fun provideTaskDao(database: PratinityaDatabase): TaskDao = database.taskDao()

    @Provides
    @Singleton
    fun provideSubtaskDao(database: PratinityaDatabase): SubtaskDao = database.subtaskDao()

    @Provides
    @Singleton
    fun provideReminderDao(database: PratinityaDatabase): ReminderDao = database.reminderDao()

    @Provides
    @Singleton
    fun provideAttachmentDao(database: PratinityaDatabase): AttachmentDao = database.attachmentDao()

    @Provides
    @Singleton
    fun provideTimeSessionDao(database: PratinityaDatabase): TimeSessionDao = database.timeSessionDao()

    @Provides
    @Singleton
    fun provideTagDao(database: PratinityaDatabase): TagDao = database.tagDao()

    @Provides
    @Singleton
    fun provideBackupDao(database: PratinityaDatabase): BackupDao = database.backupDao()
}
