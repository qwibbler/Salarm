package com.qwibbler.salarm.salah;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface CustomMasjidDao {

    @Query("SELECT * FROM custom_masjids")
    List<CustomMasjid> getAll();

    @Query("SELECT * FROM custom_masjids WHERE id = :id")
    CustomMasjid getById(long id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(CustomMasjid customMasjid);

    @Update
    void update(CustomMasjid customMasjid);

    @Delete
    void delete(CustomMasjid customMasjid);

    @Query("DELETE FROM custom_masjids WHERE id = :id")
    void deleteById(long id);
}
