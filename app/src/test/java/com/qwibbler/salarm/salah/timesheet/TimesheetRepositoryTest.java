package com.qwibbler.salarm.salah.timesheet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;

import com.qwibbler.salarm.salah.RelationalRule;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

public class TimesheetRepositoryTest {

    private Context mContext;
    private SharedPreferences mPrefs;

    @Before
    public void setUp() {
        mContext = mock(Context.class);
        mPrefs = mock(SharedPreferences.class);

        ApplicationInfo appInfo = new ApplicationInfo();
        appInfo.dataDir = "/tmp";
        when(mContext.getApplicationInfo()).thenReturn(appInfo);

        when(mContext.getApplicationContext()).thenReturn(mContext);
        when(mContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mPrefs);

        // Fallback for any un-stubbed pref key to return its default value argument
        when(mPrefs.getString(anyString(), anyString())).thenAnswer(invocation -> invocation.getArgument(1));

        // Default mock preferences
        when(mPrefs.getString("salah_latitude", "0.0")).thenReturn("24.8607");
        when(mPrefs.getString("salah_longitude", "0.0")).thenReturn("67.0011");
        when(mPrefs.getString("salah_view_latitude", "24.8607")).thenReturn("24.8607");
        when(mPrefs.getString("salah_view_longitude", "67.0011")).thenReturn("67.0011");
        when(mPrefs.getString("salah_calc_method", "MUSLIM_WORLD_LEAGUE")).thenReturn("KARACHI");
        when(mPrefs.getString("salah_madhab", "HANAFI")).thenReturn("HANAFI");
        when(mPrefs.getString("salah_display_timezone", TimeZone.getDefault().getID())).thenReturn("UTC");
        when(mPrefs.getBoolean("salah_show_both_asr", false)).thenReturn(false);
        when(mPrefs.getBoolean("salah_show_both_asr_in_salah_times", false)).thenReturn(false);

        TimesheetRepository.clearCache();
    }

    @Test
    public void testContainsYearPattern() {
        assertTrue(TimesheetRepository.containsYearPattern("yyyy-MM-dd"));
        assertTrue(TimesheetRepository.containsYearPattern("dd/MM/yyyy"));
        assertTrue(TimesheetRepository.containsYearPattern("yy-MM-dd"));
        assertTrue(TimesheetRepository.containsYearPattern("Y-MM-dd"));

        assertFalse(TimesheetRepository.containsYearPattern("MMM dd"));
        assertFalse(TimesheetRepository.containsYearPattern("MMM-dd"));
        assertFalse(TimesheetRepository.containsYearPattern("MM-dd"));
        assertFalse(TimesheetRepository.containsYearPattern("dd MMM"));
        assertFalse(TimesheetRepository.containsYearPattern(null));
    }

    @Test
    public void testInitialLoadOnlyCalculatesSelectedColumns() {
        TimesheetColumnItem fajr = new TimesheetColumnItem("BASIC:FAJR", "Fajr", null, true, false, 0, null, RelationalRule.AnchorEvent.FAJR);
        TimesheetColumnItem dhuhr = new TimesheetColumnItem("BASIC:DHUHR", "Dhuhr", null, true, false, 0, null, RelationalRule.AnchorEvent.DHUHR);

        List<TimesheetColumnItem> selectedCols = new ArrayList<>();
        selectedCols.add(fajr);
        selectedCols.add(dhuhr);

        Calendar start = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        start.set(2026, Calendar.JANUARY, 1, 0, 0, 0);
        Calendar end = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        end.set(2026, Calendar.JANUARY, 5, 0, 0, 0);

        List<TimesheetRow> rows = TimesheetRepository.generateTimesheetRows(mContext, selectedCols, "MMM dd", start.getTime(), end.getTime());
        assertEquals(5, rows.size());
        assertEquals(2, rows.get(0).cellValues.size());

        // Exactly 2 selected columns * 5 days = 10 total calculations
        assertEquals(10, TimesheetRepository.getCalculationCount());
    }

    @Test
    public void testMemoizationReusesCachedValuesOnColumnDeselectionAndReorder() {
        TimesheetColumnItem fajr = new TimesheetColumnItem("BASIC:FAJR", "Fajr", null, true, false, 0, null, RelationalRule.AnchorEvent.FAJR);
        TimesheetColumnItem dhuhr = new TimesheetColumnItem("BASIC:DHUHR", "Dhuhr", null, true, false, 0, null, RelationalRule.AnchorEvent.DHUHR);
        TimesheetColumnItem asr = new TimesheetColumnItem("BASIC:ASR", "Asr", null, true, false, 0, null, RelationalRule.AnchorEvent.ASR_HANAFI);
        TimesheetColumnItem maghrib = new TimesheetColumnItem("BASIC:MAGHRIB", "Maghrib", null, true, false, 0, null, RelationalRule.AnchorEvent.MAGHRIB);

        List<TimesheetColumnItem> cols4 = new ArrayList<>();
        cols4.add(fajr);
        cols4.add(dhuhr);
        cols4.add(asr);
        cols4.add(maghrib);

        Calendar start = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        start.set(2026, Calendar.JANUARY, 1, 0, 0, 0);
        Calendar end = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        end.set(2026, Calendar.JANUARY, 10, 0, 0, 0);

        // 1. Initial generation for 4 columns x 10 days
        List<TimesheetRow> rows1 = TimesheetRepository.generateTimesheetRows(mContext, cols4, "MMM dd", start.getTime(), end.getTime());
        assertEquals(10, rows1.size());
        assertEquals(4, rows1.get(0).cellValues.size());
        long calcCount1 = TimesheetRepository.getCalculationCount();
        assertEquals(40, calcCount1); // 4 columns * 10 days = 40 calculations

        // 2. Deselect 1 column (Dhuhr) -> 3 columns remain
        List<TimesheetColumnItem> cols3 = new ArrayList<>();
        cols3.add(fajr);
        cols3.add(asr);
        cols3.add(maghrib);

        List<TimesheetRow> rows2 = TimesheetRepository.generateTimesheetRows(mContext, cols3, "MMM dd", start.getTime(), end.getTime());
        assertEquals(10, rows2.size());
        assertEquals(3, rows2.get(0).cellValues.size());
        // Calculation count MUST NOT change!
        assertEquals(calcCount1, TimesheetRepository.getCalculationCount());

        // 3. Reorder columns (Maghrib, Fajr, Asr)
        List<TimesheetColumnItem> reordered = new ArrayList<>();
        reordered.add(maghrib);
        reordered.add(fajr);
        reordered.add(asr);

        List<TimesheetRow> rows3 = TimesheetRepository.generateTimesheetRows(mContext, reordered, "MMM dd", start.getTime(), end.getTime());
        assertEquals(10, rows3.size());
        assertEquals(3, rows3.get(0).cellValues.size());
        // Calculation count STILL MUST NOT change!
        assertEquals(calcCount1, TimesheetRepository.getCalculationCount());
    }

    @Test
    public void testMemoizationOnlyCalculatesMissingColumn() {
        TimesheetColumnItem fajr = new TimesheetColumnItem("BASIC:FAJR", "Fajr", null, true, false, 0, null, RelationalRule.AnchorEvent.FAJR);
        TimesheetColumnItem dhuhr = new TimesheetColumnItem("BASIC:DHUHR", "Dhuhr", null, true, false, 0, null, RelationalRule.AnchorEvent.DHUHR);
        TimesheetColumnItem isha = new TimesheetColumnItem("BASIC:ISHA", "Isha", null, true, false, 0, null, RelationalRule.AnchorEvent.ISHA);

        List<TimesheetColumnItem> initialCols = new ArrayList<>();
        initialCols.add(fajr);
        initialCols.add(dhuhr);

        Calendar start = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        start.set(2026, Calendar.JANUARY, 1, 0, 0, 0);
        Calendar end = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        end.set(2026, Calendar.JANUARY, 5, 0, 0, 0);

        // 2 columns x 5 days = 10 calculations
        TimesheetRepository.generateTimesheetRows(mContext, initialCols, "MMM dd", start.getTime(), end.getTime());
        assertEquals(10, TimesheetRepository.getCalculationCount());

        // Add 1 new uncached column (Isha) -> total 3 columns
        List<TimesheetColumnItem> expandedCols = new ArrayList<>();
        expandedCols.add(fajr);
        expandedCols.add(dhuhr);
        expandedCols.add(isha);

        TimesheetRepository.generateTimesheetRows(mContext, expandedCols, "MMM dd", start.getTime(), end.getTime());
        // Only 5 calculations for Isha should be added -> total 15
        assertEquals(15, TimesheetRepository.getCalculationCount());
    }

    @Test
    public void testDateFormatChangeReusesCachedEventData() {
        TimesheetColumnItem fajr = new TimesheetColumnItem("BASIC:FAJR", "Fajr", null, true, false, 0, null, RelationalRule.AnchorEvent.FAJR);
        List<TimesheetColumnItem> cols = new ArrayList<>();
        cols.add(fajr);

        Calendar start = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        start.set(2026, Calendar.JANUARY, 1, 0, 0, 0);
        Calendar end = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        end.set(2026, Calendar.JANUARY, 3, 0, 0, 0);

        List<TimesheetRow> rowsFormat1 = TimesheetRepository.generateTimesheetRows(mContext, cols, "MMM dd", start.getTime(), end.getTime());
        long initialCalcs = TimesheetRepository.getCalculationCount();
        assertEquals(3, initialCalcs);
        assertEquals("Jan 01", rowsFormat1.get(0).formattedDate);

        // Change date format pattern
        List<TimesheetRow> rowsFormat2 = TimesheetRepository.generateTimesheetRows(mContext, cols, "yyyy-MM-dd", start.getTime(), end.getTime());
        assertEquals(initialCalcs, TimesheetRepository.getCalculationCount());
        assertEquals("2026-01-01", rowsFormat2.get(0).formattedDate);
    }

    @Test
    public void testCacheInvalidatedWhenSettingsChange() {
        TimesheetColumnItem fajr = new TimesheetColumnItem("BASIC:FAJR", "Fajr", null, true, false, 0, null, RelationalRule.AnchorEvent.FAJR);
        List<TimesheetColumnItem> cols = new ArrayList<>();
        cols.add(fajr);

        Calendar start = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        start.set(2026, Calendar.JANUARY, 1, 0, 0, 0);
        Calendar end = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        end.set(2026, Calendar.JANUARY, 2, 0, 0, 0);

        TimesheetRepository.generateTimesheetRows(mContext, cols, "MMM dd", start.getTime(), end.getTime());
        long calcCount1 = TimesheetRepository.getCalculationCount();
        assertEquals(2, calcCount1);

        // Change location setting (latitude)
        when(mPrefs.getString("salah_view_latitude", "24.8607")).thenReturn("51.5074");

        TimesheetRepository.generateTimesheetRows(mContext, cols, "MMM dd", start.getTime(), end.getTime());
        long calcCount2 = TimesheetRepository.getCalculationCount();
        // Since context changed, cache was cleared and re-calculated!
        assertEquals(2, calcCount2); // Cache clear reset counter to 0 and added 2
    }
}
