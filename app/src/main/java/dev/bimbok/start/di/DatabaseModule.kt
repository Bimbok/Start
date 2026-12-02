package dev.bimbok.start.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.bimbok.start.data.local.TodoDatabase
import dev.bimbok.start.data.local.dao.TodoDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TodoDatabase {
        return Room.databaseBuilder(
            context,
            TodoDatabase::class.java,
            "todo_db"
        ).addMigrations(
            TodoDatabase.MIGRATION_1_2,
            TodoDatabase.MIGRATION_2_3,
            TodoDatabase.MIGRATION_3_4,
            TodoDatabase.MIGRATION_4_5,
            TodoDatabase.MIGRATION_5_6
        ).build()
    }

    @Provides
    fun provideTodoDao(database: TodoDatabase): TodoDao {
        return database.todoDao()
    }
}
