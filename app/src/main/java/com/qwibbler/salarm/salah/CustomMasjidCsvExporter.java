package com.qwibbler.salarm.salah;

import android.content.Context;
import android.net.Uri;
import android.widget.Toast;

import com.qwibbler.salarm.base.AppExecutors;
import com.qwibbler.salarm.utils.LogUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class CustomMasjidCsvExporter {

    public static String generateCsv(CustomMasjid customMasjid, List<CustomMasjidTimetableEntry> entries) {
        StringBuilder sb = new StringBuilder();
        if (customMasjid != null && customMasjid.name != null && !customMasjid.name.trim().isEmpty()) {
            sb.append("# Name: ").append(customMasjid.name.trim()).append("\n");
        }
        sb.append("Date,Fajr,Dhuhr,Asr,Maghrib,Isha,Juma\n");

        if (entries != null) {
            for (CustomMasjidTimetableEntry entry : entries) {
                sb.append(entry.date != null ? entry.date : "").append(",")
                    .append(entry.fajr != null ? entry.fajr : "").append(",")
                    .append(entry.dhuhr != null ? entry.dhuhr : "").append(",")
                    .append(entry.asr != null ? entry.asr : "").append(",")
                    .append(entry.maghrib != null ? entry.maghrib : "").append(",")
                    .append(entry.isha != null ? entry.isha : "").append(",")
                    .append(entry.juma != null ? entry.juma : "").append("\n");
            }
        }

        return sb.toString();
    }

    public static void exportCsv(Context context, CustomMasjid customMasjid, List<CustomMasjidTimetableEntry> entries, Uri uri) {
        String csv = generateCsv(customMasjid, entries);
        try (OutputStream out = context.getContentResolver().openOutputStream(uri)) {
            if (out != null) {
                out.write(csv.getBytes(StandardCharsets.UTF_8));
                AppExecutors.getMainThread().post(() ->
                    Toast.makeText(context, "Exported CSV timetable successfully", Toast.LENGTH_SHORT).show());
            }
        } catch (IOException e) {
            LogUtils.e("Failed to export CSV timetable", e);
            AppExecutors.getMainThread().post(() ->
                Toast.makeText(context, "Failed to export CSV timetable", Toast.LENGTH_SHORT).show());
        }
    }
}
