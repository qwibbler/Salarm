package com.qwibbler.salarm.salah;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.util.Objects;

@Entity(tableName = "custom_masjids")
public class CustomMasjid {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public String name;
    public String iconUri;
    public boolean showMasjidEvents;
    public double latitude;
    public double longitude;
    public String address;
    public String cityName;
    public String countryName;
    public String timezoneId;

    public CustomMasjid() {
        this.showMasjidEvents = true;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CustomMasjid that = (CustomMasjid) o;
        return id == that.id &&
            showMasjidEvents == that.showMasjidEvents &&
            Double.compare(that.latitude, latitude) == 0 &&
            Double.compare(that.longitude, longitude) == 0 &&
            Objects.equals(name, that.name) &&
            Objects.equals(iconUri, that.iconUri) &&
            Objects.equals(address, that.address) &&
            Objects.equals(cityName, that.cityName) &&
            Objects.equals(countryName, that.countryName) &&
            Objects.equals(timezoneId, that.timezoneId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, iconUri, showMasjidEvents, latitude, longitude, address, cityName, countryName, timezoneId);
    }
}
