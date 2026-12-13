package ru.taurlom.tnote.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ru.taurlom.tnote.data.local.AppDatabase
import ru.taurlom.tnote.data.local.CaldavDao
import ru.taurlom.tnote.data.local.CaldavTombstoneDao
import ru.taurlom.tnote.data.local.CalendarNoteDao
import ru.taurlom.tnote.data.local.CategoryDao
import ru.taurlom.tnote.data.local.DocumentDao
import ru.taurlom.tnote.data.local.NoteDao
import ru.taurlom.tnote.data.local.ScheduledEventDao
import ru.taurlom.tnote.data.local.TaskDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase = AppDatabase.builder(context)
        // Никакого destructive fallback: отсутствие миграции должно падать
        // loudly на этапе разработки, а не молча стирать пользовательские данные.
        .build()

    @Provides
    fun provideCategoryDao(database: AppDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideTaskDao(database: AppDatabase): TaskDao = database.taskDao()

    @Provides
    fun provideCalendarNoteDao(database: AppDatabase): CalendarNoteDao = database.calendarNoteDao()

    @Provides
    fun provideScheduledEventDao(database: AppDatabase): ScheduledEventDao = database.scheduledEventDao()

    @Provides
    fun provideCaldavDao(database: AppDatabase): CaldavDao = database.caldavDao()

    @Provides
    fun provideCaldavTombstoneDao(database: AppDatabase): CaldavTombstoneDao = database.caldavTombstoneDao()

    @Provides
    fun provideDocumentDao(database: AppDatabase): DocumentDao = database.documentDao()

    @Provides
    fun provideNoteDao(database: AppDatabase): NoteDao = database.noteDao()
}
