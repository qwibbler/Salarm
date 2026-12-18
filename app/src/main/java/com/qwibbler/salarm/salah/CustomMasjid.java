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
                Objects.equals(name, that.name) &&
                Objects.equals(iconUri, that.iconUri);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, iconUri, showMasjidEvents);
    }
}
