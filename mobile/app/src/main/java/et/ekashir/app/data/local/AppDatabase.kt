package et.ekashir.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import et.ekashir.app.data.local.dao.*
import et.ekashir.app.data.local.entities.*

@Database(
    entities = [
        TripEntity::class,
        TransactionEntity::class,
        AllocationEntity::class,
        ExpenseEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun transactionDao(): TransactionDao
    abstract fun allocationDao(): AllocationDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rideledger_offline.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
