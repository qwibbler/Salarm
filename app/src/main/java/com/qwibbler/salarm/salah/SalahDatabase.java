package com.qwibbler.salarm.salah;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {RelationalRule.class, CityCoordinate.class, Masjid.class, MasjidEvent.class, CustomMasjid.class, CustomMasjidTimetableEntry.class}, version = 24)
public abstract class SalahDatabase extends RoomDatabase {

    static final Migration MIGRATION_6_8 = new Migration(6, 8) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `adjustmentMinutes` INTEGER NOT NULL DEFAULT 0");
        }
    };
    static final Migration MIGRATION_8_9 = new Migration(8, 9) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `masjids` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT, `showMasjidEvents` INTEGER NOT NULL, `intervalsCount` INTEGER NOT NULL, `boundary1` INTEGER NOT NULL, `boundary2` INTEGER NOT NULL)");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `masjidId` INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `anchorIsMax` INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `clipIsMax` INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `masjidSalahType` TEXT");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `isSelected` INTEGER NOT NULL DEFAULT 0");
        }
    };
    static final Migration MIGRATION_9_10 = new Migration(9, 10) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `anchorMasjidId` INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `anchorMasjidSalahType` TEXT");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `clipMasjidId` INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `clipMasjidSalahType` TEXT");
        }
    };
    static final Migration MIGRATION_10_11 = new Migration(10, 11) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `isManuallyDeselected` INTEGER NOT NULL DEFAULT 0");
        }
    };
    static final Migration MIGRATION_11_12 = new Migration(11, 12) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `isFixedTime` INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `fixedHour` INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `relational_rules` ADD COLUMN `fixedMinute` INTEGER NOT NULL DEFAULT 0");
        }
    };
    static final Migration MIGRATION_12_13 = new Migration(12, 13) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("DROP TABLE IF EXISTS `masjid_events` ");
            database.execSQL("DROP TABLE IF EXISTS `relational_rules_new` ");

            database.execSQL("CREATE TABLE `masjid_events` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`masjidId` INTEGER NOT NULL, " +
                "`salahType` TEXT, " +
                "`isSelected` INTEGER NOT NULL, " +
                "`isManuallyDeselected` INTEGER NOT NULL, " +
                "`isFixedTime` INTEGER, " +
                "`fixedHour` INTEGER, " +
                "`fixedMinute` INTEGER, " +
                "`anchor_basicEvent` TEXT, " +
                "`anchor_masjidEventId` INTEGER, " +
                "`anchor_isMax` INTEGER, " +
                "`calc_offsetMinutes` INTEGER, " +
                "`calc_roundingDirection` TEXT, " +
                "`calc_roundingIntervalMinutes` INTEGER, " +
                "`calc_adjustmentMinutes` INTEGER, " +
                "`clip_offsetMinutes` INTEGER, " +
                "`clip_roundingDirection` TEXT, " +
                "`clip_roundingIntervalMinutes` INTEGER, " +
                "`clip_boundaryType` TEXT, " +
                "`clip_anchor_basicEvent` TEXT, " +
                "`clip_anchor_masjidEventId` INTEGER, " +
                "`clip_anchor_isMax` INTEGER)");

            database.execSQL("INSERT INTO `masjid_events` (" +
                "masjidId, salahType, isSelected, isManuallyDeselected, isFixedTime, fixedHour, fixedMinute, " +
                "anchor_basicEvent, anchor_masjidEventId, anchor_isMax, " +
                "calc_offsetMinutes, calc_roundingDirection, calc_roundingIntervalMinutes, calc_adjustmentMinutes, " +
                "clip_offsetMinutes, clip_roundingDirection, clip_roundingIntervalMinutes, clip_boundaryType, " +
                "clip_anchor_basicEvent, clip_anchor_masjidEventId, clip_anchor_isMax) " +
                "SELECT masjidId, masjidSalahType, isSelected, isManuallyDeselected, " +
                "COALESCE(isFixedTime, 0), COALESCE(fixedHour, 0), COALESCE(fixedMinute, 0), " +
                "anchorEvent, NULL, COALESCE(anchorIsMax, 0), " +
                "COALESCE(offsetMinutes, 0), roundingDirection, COALESCE(roundingIntervalMinutes, 0), COALESCE(adjustmentMinutes, 0), " +
                "clip_clipOffsetMinutes, clip_clipRoundingDirection, clip_clipRoundingIntervalMinutes, clip_boundaryType, " +
                "clip_clipEvent, NULL, COALESCE(clipIsMax, 0) " +
                "FROM `relational_rules` WHERE masjidSalahType IS NOT NULL AND masjidId > 0");

            database.execSQL("CREATE TABLE `relational_rules_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`enabled` INTEGER NOT NULL, " +
                "`masjidId` INTEGER NOT NULL, " +
                "`masjidSalahType` TEXT, " +
                "`isSelected` INTEGER NOT NULL, " +
                "`isManuallyDeselected` INTEGER NOT NULL, " +
                "`autostopEnabled` INTEGER NOT NULL, " +
                "`autostopOffsetMinutes` INTEGER NOT NULL, " +
                "`isFixedTime` INTEGER, " +
                "`fixedHour` INTEGER, " +
                "`fixedMinute` INTEGER, " +
                "`anchor_basicEvent` TEXT, " +
                "`anchor_masjidEventId` INTEGER, " +
                "`anchor_isMax` INTEGER, " +
                "`calc_offsetMinutes` INTEGER, " +
                "`calc_roundingDirection` TEXT, " +
                "`calc_roundingIntervalMinutes` INTEGER, " +
                "`calc_adjustmentMinutes` INTEGER, " +
                "`clip_offsetMinutes` INTEGER, " +
                "`clip_roundingDirection` TEXT, " +
                "`clip_roundingIntervalMinutes` INTEGER, " +
                "`clip_boundaryType` TEXT, " +
                "`clip_anchor_basicEvent` TEXT, " +
                "`clip_anchor_masjidEventId` INTEGER, " +
                "`clip_anchor_isMax` INTEGER, " +
                "`autostop_basicEvent` TEXT, " +
                "`autostop_masjidEventId` INTEGER, " +
                "`autostop_isMax` INTEGER)");

            database.execSQL("INSERT INTO `relational_rules_new` (" +
                "id, enabled, masjidId, masjidSalahType, isSelected, isManuallyDeselected, " +
                "autostopEnabled, autostopOffsetMinutes, " +
                "isFixedTime, fixedHour, fixedMinute, " +
                "anchor_basicEvent, anchor_masjidEventId, anchor_isMax, " +
                "calc_offsetMinutes, calc_roundingDirection, calc_roundingIntervalMinutes, calc_adjustmentMinutes, " +
                "clip_offsetMinutes, clip_roundingDirection, clip_roundingIntervalMinutes, clip_boundaryType, " +
                "clip_anchor_basicEvent, clip_anchor_masjidEventId, clip_anchor_isMax, " +
                "autostop_basicEvent, autostop_masjidEventId, autostop_isMax) " +
                "SELECT id, enabled, masjidId, masjidSalahType, isSelected, isManuallyDeselected, " +
                "COALESCE(autostopEnabled, 0), COALESCE(autostopOffsetMinutes, 0), " +
                "COALESCE(isFixedTime, 0), COALESCE(fixedHour, 0), COALESCE(fixedMinute, 0), " +
                "anchorEvent, NULL, COALESCE(anchorIsMax, 0), " +
                "COALESCE(offsetMinutes, 0), roundingDirection, COALESCE(roundingIntervalMinutes, 0), COALESCE(adjustmentMinutes, 0), " +
                "clip_clipOffsetMinutes, clip_clipRoundingDirection, clip_clipRoundingIntervalMinutes, clip_boundaryType, " +
                "clip_clipEvent, NULL, COALESCE(clipIsMax, 0), " +
                "autostopAnchorEvent, NULL, 0 " +
                "FROM `relational_rules` WHERE masjidSalahType IS NULL OR masjidId = 0");


            database.execSQL("UPDATE `relational_rules_new` SET anchor_masjidEventId = (" +
                "SELECT me.id FROM masjid_events me " +
                "INNER JOIN relational_rules old ON me.masjidId = old.anchorMasjidId AND me.salahType = old.anchorMasjidSalahType " +
                "WHERE old.id = relational_rules_new.id LIMIT 1) " +
                "WHERE id IN (SELECT id FROM relational_rules WHERE anchorMasjidId > 0)");

            database.execSQL("UPDATE `relational_rules_new` SET clip_anchor_masjidEventId = (" +
                "SELECT me.id FROM masjid_events me " +
                "INNER JOIN relational_rules old ON me.masjidId = old.clipMasjidId AND me.salahType = old.clipMasjidSalahType " +
                "WHERE old.id = relational_rules_new.id LIMIT 1) " +
                "WHERE id IN (SELECT id FROM relational_rules WHERE clipMasjidId > 0)");

            database.execSQL("DROP TABLE `relational_rules` ");
            database.execSQL("ALTER TABLE `relational_rules_new` RENAME TO `relational_rules` ");
        }
    };
    static final Migration MIGRATION_13_14 = new Migration(13, 14) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `iconUri` TEXT");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `latitude` REAL NOT NULL DEFAULT 0.0");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `longitude` REAL NOT NULL DEFAULT 0.0");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `address` TEXT");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `cityName` TEXT");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `countryName` TEXT");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `timezoneId` TEXT");
        }
    };
    static final Migration MIGRATION_14_15 = new Migration(14, 15) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `calcMethod` TEXT");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `madhab` TEXT");
        }
    };
    static final Migration MIGRATION_15_16 = new Migration(15, 16) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `dndEnabled` INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `dndBeforeMinutes` INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `dndAfterMinutes` INTEGER NOT NULL DEFAULT 10");
        }
    };
    static final Migration MIGRATION_16_17 = new Migration(16, 17) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            try {
                database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `dndEnabled` INTEGER NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
            }
            try {
                database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `dndBeforeMinutes` INTEGER NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
            }
            try {
                database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `dndAfterMinutes` INTEGER NOT NULL DEFAULT 10");
            } catch (Exception ignored) {
            }
        }
    };
    static final Migration MIGRATION_17_18 = new Migration(17, 18) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            try {
                database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `dndEnabled` INTEGER NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
            }
            try {
                database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `dndBeforeMinutes` INTEGER NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
            }
            try {
                database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `dndAfterMinutes` INTEGER NOT NULL DEFAULT 10");
            } catch (Exception ignored) {
            }
        }
    };
    static final Migration MIGRATION_18_19 = new Migration(18, 19) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `relational_rules_temp` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`enabled` INTEGER NOT NULL, " +
                "`masjidId` INTEGER NOT NULL, " +
                "`masjidSalahType` TEXT, " +
                "`isSelected` INTEGER NOT NULL, " +
                "`isManuallyDeselected` INTEGER NOT NULL, " +
                "`autostopEnabled` INTEGER NOT NULL, " +
                "`autostopOffsetMinutes` INTEGER NOT NULL, " +
                "`isFixedTime` INTEGER, " +
                "`fixedHour` INTEGER, " +
                "`fixedMinute` INTEGER, " +
                "`anchor_basicEvent` TEXT, " +
                "`anchor_masjidEventId` INTEGER, " +
                "`anchor_isMax` INTEGER, " +
                "`calc_offsetMinutes` INTEGER, " +
                "`calc_roundingDirection` TEXT, " +
                "`calc_roundingIntervalMinutes` INTEGER, " +
                "`calc_adjustmentMinutes` INTEGER, " +
                "`clip_offsetMinutes` INTEGER, " +
                "`clip_roundingDirection` TEXT, " +
                "`clip_roundingIntervalMinutes` INTEGER, " +
                "`clip_boundaryType` TEXT, " +
                "`clip_anchor_basicEvent` TEXT, " +
                "`clip_anchor_masjidEventId` INTEGER, " +
                "`clip_anchor_isMax` INTEGER, " +
                "`autostop_basicEvent` TEXT, " +
                "`autostop_masjidEventId` INTEGER, " +
                "`autostop_isMax` INTEGER)");

            database.execSQL("INSERT OR IGNORE INTO `relational_rules_temp` (" +
                "id, enabled, masjidId, masjidSalahType, isSelected, isManuallyDeselected, " +
                "autostopEnabled, autostopOffsetMinutes, isFixedTime, fixedHour, fixedMinute, " +
                "anchor_basicEvent, anchor_masjidEventId, anchor_isMax, " +
                "calc_offsetMinutes, calc_roundingDirection, calc_roundingIntervalMinutes, calc_adjustmentMinutes, " +
                "clip_offsetMinutes, clip_roundingDirection, clip_roundingIntervalMinutes, clip_boundaryType, " +
                "clip_anchor_basicEvent, clip_anchor_masjidEventId, clip_anchor_isMax, " +
                "autostop_basicEvent, autostop_masjidEventId, autostop_isMax) " +
                "SELECT id, enabled, masjidId, masjidSalahType, isSelected, isManuallyDeselected, " +
                "autostopEnabled, autostopOffsetMinutes, isFixedTime, fixedHour, fixedMinute, " +
                "anchor_basicEvent, anchor_masjidEventId, anchor_isMax, " +
                "calc_offsetMinutes, calc_roundingDirection, calc_roundingIntervalMinutes, calc_adjustmentMinutes, " +
                "clip_offsetMinutes, clip_roundingDirection, clip_roundingIntervalMinutes, clip_boundaryType, " +
                "clip_anchor_basicEvent, clip_anchor_masjidEventId, clip_anchor_isMax, " +
                "autostop_basicEvent, autostop_masjidEventId, autostop_isMax " +
                "FROM `relational_rules`");

            database.execSQL("DROP TABLE `relational_rules`");
            database.execSQL("ALTER TABLE `relational_rules_temp` RENAME TO `relational_rules`");
        }
    };
    static final Migration MIGRATION_19_20 = new Migration(19, 20) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `highLatitudeRule` TEXT");
        }
    };
    static final Migration MIGRATION_20_21 = new Migration(20, 21) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `displayName` TEXT");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `subtitle` TEXT");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `footerTextFront` TEXT");
            database.execSQL("ALTER TABLE `masjids` ADD COLUMN `footerTextBack` TEXT");
        }
    };
    static final Migration MIGRATION_21_22 = new Migration(21, 22) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            try {
                database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `customMasjidId` INTEGER NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
            }
            database.execSQL("CREATE TABLE IF NOT EXISTS `custom_masjids` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT, " +
                "`iconUri` TEXT, " +
                "`showMasjidEvents` INTEGER NOT NULL DEFAULT 1)");
            database.execSQL("CREATE TABLE IF NOT EXISTS `custom_masjid_timetable_entries` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`customMasjidId` INTEGER NOT NULL, " +
                "`date` TEXT, " +
                "`fajr` TEXT, " +
                "`sunrise` TEXT, " +
                "`dhuhr` TEXT, " +
                "`asr` TEXT, " +
                "`maghrib` TEXT, " +
                "`isha` TEXT, " +
                "`juma` TEXT)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_masjid_timetable_entries_customMasjidId_date` ON `custom_masjid_timetable_entries` (`customMasjidId`, `date`)");
        }
    };
    static final Migration MIGRATION_22_23 = new Migration(22, 23) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            try {
                database.execSQL("ALTER TABLE `masjid_events` ADD COLUMN `customMasjidId` INTEGER NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
            }
            database.execSQL("CREATE TABLE IF NOT EXISTS `custom_masjids` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT, " +
                "`iconUri` TEXT, " +
                "`showMasjidEvents` INTEGER NOT NULL DEFAULT 1)");
            database.execSQL("CREATE TABLE IF NOT EXISTS `custom_masjid_timetable_entries` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`customMasjidId` INTEGER NOT NULL, " +
                "`date` TEXT, " +
                "`fajr` TEXT, " +
                "`sunrise` TEXT, " +
                "`dhuhr` TEXT, " +
                "`asr` TEXT, " +
                "`maghrib` TEXT, " +
                "`isha` TEXT, " +
                "`juma` TEXT)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_masjid_timetable_entries_customMasjidId_date` ON `custom_masjid_timetable_entries` (`customMasjidId`, `date`)");
            database.execSQL("DROP TABLE IF EXISTS `masjid_timetable_entries`");

            try {
                database.execSQL("CREATE TABLE IF NOT EXISTS `masjids_temp` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT, " +
                    "`showMasjidEvents` INTEGER NOT NULL, " +
                    "`intervalsCount` INTEGER NOT NULL, " +
                    "`boundary1` INTEGER NOT NULL, " +
                    "`boundary2` INTEGER NOT NULL, " +
                    "`iconUri` TEXT, " +
                    "`latitude` REAL NOT NULL, " +
                    "`longitude` REAL NOT NULL, " +
                    "`address` TEXT, " +
                    "`cityName` TEXT, " +
                    "`countryName` TEXT, " +
                    "`timezoneId` TEXT, " +
                    "`calcMethod` TEXT, " +
                    "`madhab` TEXT, " +
                    "`highLatitudeRule` TEXT, " +
                    "`displayName` TEXT, " +
                    "`subtitle` TEXT, " +
                    "`footerTextFront` TEXT, " +
                    "`footerTextBack` TEXT)");

                database.execSQL("INSERT INTO `masjids_temp` (" +
                    "id, name, showMasjidEvents, intervalsCount, boundary1, boundary2, iconUri, latitude, longitude, address, cityName, countryName, timezoneId, calcMethod, madhab, highLatitudeRule, displayName, subtitle, footerTextFront, footerTextBack) " +
                    "SELECT id, name, showMasjidEvents, intervalsCount, boundary1, boundary2, iconUri, latitude, longitude, address, cityName, countryName, timezoneId, calcMethod, madhab, highLatitudeRule, displayName, subtitle, footerTextFront, footerTextBack FROM `masjids`");

                database.execSQL("DROP TABLE `masjids`");
                database.execSQL("ALTER TABLE `masjids_temp` RENAME TO `masjids`");
            } catch (Exception ignored) {
            }
        }
    };
    static final Migration MIGRATION_23_24 = new Migration(23, 24) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            try {
                database.execSQL("ALTER TABLE `custom_masjids` ADD COLUMN `latitude` REAL NOT NULL DEFAULT 0.0");
                database.execSQL("ALTER TABLE `custom_masjids` ADD COLUMN `longitude` REAL NOT NULL DEFAULT 0.0");
                database.execSQL("ALTER TABLE `custom_masjids` ADD COLUMN `address` TEXT");
                database.execSQL("ALTER TABLE `custom_masjids` ADD COLUMN `cityName` TEXT");
                database.execSQL("ALTER TABLE `custom_masjids` ADD COLUMN `countryName` TEXT");
                database.execSQL("ALTER TABLE `custom_masjids` ADD COLUMN `timezoneId` TEXT");
            } catch (Exception ignored) {
            }
        }
    };
    private static volatile SalahDatabase INSTANCE;

    public static SalahDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (SalahDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
                            SalahDatabase.class, "salah_database")
                        .addMigrations(MIGRATION_6_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24)
                        .fallbackToDestructiveMigration()
                        .build();
                }
            }
        }
        return INSTANCE;
    }

    public static void closeDatabase() {
        synchronized (SalahDatabase.class) {
            if (INSTANCE != null) {
                try {
                    INSTANCE.close();
                } catch (Exception ignored) {
                }
                INSTANCE = null;
            }
        }
    }

    public abstract RelationalRuleDao relationalRuleDao();

    public abstract CityCoordinateDao cityCoordinateDao();

    public abstract MasjidDao masjidDao();

    public abstract MasjidEventDao masjidEventDao();

    public abstract CustomMasjidDao customMasjidDao();

    public abstract CustomMasjidTimetableEntryDao customMasjidTimetableEntryDao();
}
