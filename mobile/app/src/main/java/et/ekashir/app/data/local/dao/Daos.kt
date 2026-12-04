package et.ekashir.app.data.local.dao

import androidx.room.*
import et.ekashir.app.data.local.entities.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY startTime DESC")
    fun getAllTrips(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :id")
    suspend fun getTripById(id: String): TripEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrip(trip: TripEntity)

    @Update
    suspend fun updateTrip(trip: TripEntity)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY transactionTimestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE providerRef = :ref LIMIT 1")
    suspend fun findByProviderRef(ref: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity)
}

@Dao
interface AllocationDao {
    @Query("SELECT * FROM payment_allocations WHERE tripId = :tripId")
    suspend fun getAllocationsForTrip(tripId: String): List<AllocationEntity>

    @Query("SELECT * FROM payment_allocations WHERE transactionId = :txId")
    suspend fun getAllocationsForTransaction(txId: String): List<AllocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllocation(allocation: AllocationEntity)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY expenseDate DESC")
    fun getAllExpenses(): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity)
}
