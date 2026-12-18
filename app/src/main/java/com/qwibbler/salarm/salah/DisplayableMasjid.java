package com.qwibbler.salarm.salah;

import java.util.Objects;

public class DisplayableMasjid {
    private final Masjid masjid;
    private final CustomMasjid customMasjid;

    public DisplayableMasjid(Masjid masjid) {
        this.masjid = masjid;
        this.customMasjid = null;
    }

    public DisplayableMasjid(CustomMasjid customMasjid) {
        this.masjid = null;
        this.customMasjid = customMasjid;
    }

    public boolean isCustom() {
        return customMasjid != null;
    }

    public long getId() {
        return isCustom() ? customMasjid.id : masjid.id;
    }

    public String getName() {
        return isCustom() ? (customMasjid.name != null ? customMasjid.name : "Custom Masjid") : (masjid.name != null ? masjid.name : "Masjid");
    }

    public String getIconUri() {
        return isCustom() ? customMasjid.iconUri : masjid.iconUri;
    }

    public boolean isShowMasjidEvents() {
        return isCustom() ? customMasjid.showMasjidEvents : masjid.showMasjidEvents;
    }

    public Masjid getNormalMasjid() {
        return masjid;
    }

    public CustomMasjid getCustomMasjid() {
        return customMasjid;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DisplayableMasjid that = (DisplayableMasjid) o;
        return Objects.equals(masjid, that.masjid) &&
                Objects.equals(customMasjid, that.customMasjid);
    }

    @Override
    public int hashCode() {
        return Objects.hash(masjid, customMasjid);
    }
}
