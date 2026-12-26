package kz.mybudget.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kz.mybudget.data.local.entity.RateEntity
import kz.mybudget.data.local.entity.TransactionEntity
import kz.mybudget.domain.model.Category
import kz.mybudget.domain.model.TransactionType

/** Room enum-дарды мәтін ретінде сақтауы үшін @TypeConverter (13-дәріс). */
class Converters {
    @TypeConverter
    fun fromType(type: TransactionType): String = type.name

    @TypeConverter
    fun toType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromCategory(category: Category): String = category.name

    @TypeConverter
    fun toCategory(value: String): Category = Category.valueOf(value)
}

/** Операциялар DAO сұраныстары (Flow + suspend). */
@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

/** Валюта бағамдары DAO сұраныстары (13-дәріс). */
@Dao
interface RateDao {
    @Query("SELECT * FROM rates ORDER BY code ASC")
    fun observeAll(): Flow<List<RateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<RateEntity>)
}

/**
 * Room дерекқоры (singleton, 13-дәріс).
 * 1 → 2 миграциясы пайдаланушы дерегін жоймай rates кестесін қосады.
 */
@Database(
    entities = [TransactionEntity::class, RateEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class MyBudgetDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun rateDao(): RateDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rates` (
                        `code` TEXT NOT NULL,
                        `perUsd` REAL NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`code`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: MyBudgetDatabase? = null

        fun getInstance(context: Context): MyBudgetDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MyBudgetDatabase::class.java,
                    "my_budget_kz.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
