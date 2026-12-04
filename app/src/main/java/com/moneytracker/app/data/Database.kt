package com.moneytracker.app.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.OnConflictStrategy
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class Converters {
    @TypeConverter fun fromDate(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun toDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC, id DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE amountMinor = :amount AND note = :note AND date = :date LIMIT 1")
    suspend fun find(amount: Long, note: String, date: LocalDate): TransactionEntity?

    @Upsert suspend fun upsert(transaction: TransactionEntity): Long
    @Insert suspend fun insertAll(transactions: List<TransactionEntity>)
    @Delete suspend fun delete(transaction: TransactionEntity)
    @Query("DELETE FROM transactions") suspend fun deleteAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Upsert suspend fun upsert(budget: BudgetEntity)
    @Query("DELETE FROM budgets WHERE `key` = :key") suspend fun delete(key: String)
    @Query("DELETE FROM budgets") suspend fun deleteAll()
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY active DESC, nextDueDate ASC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE active = 1")
    suspend fun getActive(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun getById(id: Long): SubscriptionEntity?

    @Upsert suspend fun upsert(subscription: SubscriptionEntity): Long
    @Delete suspend fun delete(subscription: SubscriptionEntity)
    @Query("DELETE FROM subscriptions") suspend fun deleteAll()
}

@Dao
interface PendingDao {
    @Query("SELECT * FROM pending_payments WHERE status = 'PENDING' ORDER BY receivedAt DESC")
    fun observePending(): Flow<List<PendingPayment>>

    @Query("SELECT * FROM pending_payments WHERE id = :id")
    suspend fun getById(id: Long): PendingPayment?

    /** Returns -1 if this SMS was already seen. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(p: PendingPayment): Long

    @Query("UPDATE pending_payments SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: PendingStatus)

    @Query("DELETE FROM pending_payments")
    suspend fun deleteAll()

    @Query("SELECT * FROM merchant_rules WHERE merchantKey = :key")
    suspend fun rule(key: String): MerchantRule?

    /** A detected payment of the same amount close in time, e.g. the bank SMS for a GPay notification. */
    @Query(
        "SELECT * FROM pending_payments WHERE kind = 'PAYMENT' AND type = :type AND amountMinor = :amount " +
            "AND receivedAt BETWEEN :from AND :to LIMIT 1"
    )
    suspend fun findNear(type: TransactionType, amount: Long, from: Long, to: Long): PendingPayment?

    @Query("UPDATE pending_payments SET merchant = :merchant, category = :category WHERE id = :id")
    suspend fun rename(id: Long, merchant: String, category: Category)

    @Upsert suspend fun saveRule(rule: MerchantRule)

    @Query("DELETE FROM merchant_rules")
    suspend fun deleteRules()
}

@Database(
    entities = [
        TransactionEntity::class, BudgetEntity::class, SubscriptionEntity::class,
        PendingPayment::class, MerchantRule::class,
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun pendingDao(): PendingDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "money_tracker.db").build()
    }
}
