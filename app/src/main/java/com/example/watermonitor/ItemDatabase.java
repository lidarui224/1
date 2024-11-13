package com.example.watermonitor;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import android.content.Context;
import android.database.Cursor;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(entities = {Item.class, ItemSet.class}, version = 7, exportSchema = false)
@TypeConverters({Converters.class, ItemListConverter.class})
public abstract class ItemDatabase extends RoomDatabase {
    private static volatile ItemDatabase INSTANCE;

    public abstract ItemDao itemDao();
    public abstract ItemSetDao itemSetDao();
    private static final int NUMBER_OF_THREADS = 4;
    static final ExecutorService databaseWriteExecutor = Executors.newFixedThreadPool(NUMBER_OF_THREADS);

    // Define the migration strategy from version 1 to version 2
    static final Migration MIGRATION_3_4 = new Migration(6, 7) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            // 添加 time 列到 item_table
//            database.execSQL("ALTER TABLE item_table ADD COLUMN time INTEGER NOT NULL DEFAULT 0");
            boolean hasTimeColumn = false;
            Cursor cursor = database.query("PRAGMA table_info(item_table)");
            try {
                int nameIndex = cursor.getColumnIndex("name");
                while (cursor.moveToNext()) {
                    if (nameIndex != -1 && "time".equals(cursor.getString(nameIndex))) {
                        hasTimeColumn = true;
                        break;
                    }
                }
            } finally {
                cursor.close();
            }

            if (!hasTimeColumn) {
                database.execSQL("ALTER TABLE item_table ADD COLUMN time INTEGER NOT NULL DEFAULT 0");
            }
            // Add new columns for 'newSpec' and 'imageBufferList'
//            database.execSQL("ALTER TABLE item_table ADD COLUMN newSpec TEXT");
//            database.execSQL("ALTER TABLE item_table ADD COLUMN imageBufferList TEXT");

            // Create or update 'item_set_table'
            database.execSQL("CREATE TABLE IF NOT EXISTS `item_set_table` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT, " +
                    "`time` INTEGER NOT NULL, " +
                    "`number` INTEGER NOT NULL, " +
                    "`items` TEXT)");
        }
    };

    public static ItemDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (ItemDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
                                    ItemDatabase.class, "item_database")
//                            .addMigrations(MIGRATION_3_4) // Apply the migration strategy
                            .fallbackToDestructiveMigration() // Allow Room to destructively recreate database tables
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
