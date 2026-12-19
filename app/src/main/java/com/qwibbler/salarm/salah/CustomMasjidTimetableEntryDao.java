package com.qwibbler.salarm.salah;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface CustomMasjidTimetableEntryDao {

    @Query("SELECT * FROM custom_masjid_timetable_entries")
    List<CustomMasjidTimetableEntry> getAll();

    @Query("SELECT * FROM custom_masjid_timetable_entries WHERE customMasjidId = :customMasjidId")
    List<CustomMasjidTimetableEntry> getByCustomMasjidId(long customMasjidId);

    @Query("SELECT * FROM custom_masjid_timetable_entries WHERE customMasjidId = :customMasjidId AND (date = :fullDate OR date = :shortDate OR date = :numericShortDate) LIMIT 1")
    CustomMasjidTimetableEntry getEntryForDate(long customMasjidId, String fullDate, String shortDate, String numericShortDate);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<CustomMasjidTimetableEntry> entries);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(CustomMasjidTimetableEntry entry);

    @Query("DELETE FROM custom_masjid_timetable_entries WHERE customMasjidId = :customMasjidId")
    void deleteByCustomMasjidId(long customMasjidId);
}
