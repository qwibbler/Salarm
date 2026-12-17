package com.qwibbler.salarm.salah.timesheet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.qwibbler.salarm.salah.RelationalRule;

import java.util.Objects;

public class TimesheetColumnItem {

    public final String id;
    public final String originalName;
    private String customName;
    private boolean isSelected;
    public final boolean isMasjidEvent;
    public final long masjidId;
    public final String salahType;
    public final RelationalRule.AnchorEvent basicEvent;

    public TimesheetColumnItem(@NonNull String id,
                               @NonNull String originalName,
                               @Nullable String customName,
                               boolean isSelected,
                               boolean isMasjidEvent,
                               long masjidId,
                               @Nullable String salahType,
                               @Nullable RelationalRule.AnchorEvent basicEvent) {
        this.id = id;
        this.originalName = originalName;
        this.customName = customName;
        this.isSelected = isSelected;
        this.isMasjidEvent = isMasjidEvent;
        this.masjidId = masjidId;
        this.salahType = salahType;
        this.basicEvent = basicEvent;
    }

    public TimesheetColumnItem(TimesheetColumnItem other) {
        this.id = other.id;
        this.originalName = other.originalName;
        this.customName = other.customName;
        this.isSelected = other.isSelected;
        this.isMasjidEvent = other.isMasjidEvent;
        this.masjidId = other.masjidId;
        this.salahType = other.salahType;
        this.basicEvent = other.basicEvent;
    }

    /**
     * Used on the Choose Columns dialog page: CustomName (OriginalName) if custom name is present, else OriginalName.
     */
    @NonNull
    public String getChooseColumnsDisplayName() {
        if (customName != null && !customName.trim().isEmpty()) {
            return customName.trim() + " (" + originalName + ")";
        }
        return originalName;
    }

    /**
     * Used for table headers and CSV/XLSX export: CustomName if present, else OriginalName.
     */
    @NonNull
    public String getTableHeaderName() {
        if (customName != null && !customName.trim().isEmpty()) {
            return customName.trim();
        }
        return originalName;
    }

    @NonNull
    public String getDisplayName() {
        return getTableHeaderName();
    }

    @Nullable
    public String getCustomName() {
        return customName;
    }

    public void setCustomName(@Nullable String customName) {
        this.customName = customName;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public void setSelected(boolean selected) {
        isSelected = selected;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TimesheetColumnItem that = (TimesheetColumnItem) o;
        return isSelected == that.isSelected &&
                isMasjidEvent == that.isMasjidEvent &&
                masjidId == that.masjidId &&
                Objects.equals(id, that.id) &&
                Objects.equals(originalName, that.originalName) &&
                Objects.equals(customName, that.customName) &&
                Objects.equals(salahType, that.salahType) &&
                basicEvent == that.basicEvent;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, originalName, customName, isSelected, isMasjidEvent, masjidId, salahType, basicEvent);
    }
}
