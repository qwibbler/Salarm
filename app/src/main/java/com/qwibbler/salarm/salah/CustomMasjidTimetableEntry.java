package com.qwibbler.salarm.salah;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.Objects;

@Entity(
    tableName = "custom_masjid_timetable_entries",
    indices = {@Index(value = {"customMasjidId", "date"})}
)
public class CustomMasjidTimetableEntry {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long customMasjidId;

    // Date formatted as "YYYY-MM-DD" or "MM-DD"
    public String date;

    public String fajr;
    public String sunrise;
    public String dhuhr;
    public String asr;
    public String maghrib;
    public String isha;
    public String juma;

    public CustomMasjidTimetableEntry() {
    }

    public CustomMasjidTimetableEntry(long customMasjidId, String date, String fajr, String sunrise, String dhuhr, String asr, String maghrib, String isha, String juma) {
        this.customMasjidId = customMasjidId;
        this.date = date;
        this.fajr = fajr;
        this.sunrise = sunrise;
        this.dhuhr = dhuhr;
        this.asr = asr;
        this.maghrib = maghrib;
        this.isha = isha;
        this.juma = juma;
    }

    public String getTimeForSalahType(String type) {
        if (type == null) return null;
        return switch (type.toUpperCase()) {
            case "FAJR" -> fajr;
            case "SUNRISE" -> sunrise;
            case "DHUHR" -> dhuhr;
            case "ASR" -> asr;
            case "MAGHRIB" -> maghrib;
            case "ISHA" -> isha;
            case "JUMA" -> (juma != null && !juma.trim().isEmpty()) ? juma : null;
            default -> null;
        };
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CustomMasjidTimetableEntry that = (CustomMasjidTimetableEntry) o;
        return id == that.id &&
            customMasjidId == that.customMasjidId &&
            Objects.equals(date, that.date) &&
            Objects.equals(fajr, that.fajr) &&
            Objects.equals(sunrise, that.sunrise) &&
            Objects.equals(dhuhr, that.dhuhr) &&
            Objects.equals(asr, that.asr) &&
            Objects.equals(maghrib, that.maghrib) &&
            Objects.equals(isha, that.isha) &&
            Objects.equals(juma, that.juma);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, customMasjidId, date, fajr, sunrise, dhuhr, asr, maghrib, isha, juma);
    }
}
