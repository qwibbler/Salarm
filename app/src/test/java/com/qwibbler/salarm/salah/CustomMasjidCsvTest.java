package com.qwibbler.salarm.salah;

import org.junit.Assert;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

public class CustomMasjidCsvTest {

    @Test
    public void testValidCsvParsing() throws Exception {
        String csv = """
            Date,Fajr,Dhuhr,Asr,Maghrib,Isha,Juma
            2025-05-15,05:30,12:30,16:00,18:45,20:15,13:00
            MAY-16,05:29,12:30,16:01,18:46,20:16,13:00
            """;

        List<String[]> rows = CustomMasjidCsvParser.parseRawRows(new ByteArrayInputStream(csv.getBytes()));
        CustomMasjidCsvParser.ParsedResult result = CustomMasjidCsvParser.parseWithColumnMapping(
                rows, 0, 0, 1, 2, 3, 4, 5, 6, "Custom Timetable Masjid");

        Assert.assertNotNull(result);
        Assert.assertEquals(2, result.entries().size());

        CustomMasjidTimetableEntry entry1 = result.entries().get(0);
        Assert.assertEquals("MAY-15", entry1.date);
        Assert.assertEquals("05:30", entry1.fajr);
        Assert.assertEquals("12:30", entry1.dhuhr);
        Assert.assertEquals("16:00", entry1.asr);
        Assert.assertEquals("18:45", entry1.maghrib);
        Assert.assertEquals("20:15", entry1.isha);
        Assert.assertEquals("13:00", entry1.juma);

        CustomMasjidTimetableEntry entry2 = result.entries().get(1);
        Assert.assertEquals("MAY-16", entry2.date);
    }

    @Test
    public void testCsvWith12HourFormatAndHeaderName() throws Exception {
        String csv = """
            # Name: Islamic Center
            Date,Fajr,Dhuhr,Asr,Maghrib,Isha
            MAY-15,5:30 AM,12:30 PM,4:00 PM,6:45 PM,8:15 PM
            """;

        List<String[]> rows = CustomMasjidCsvParser.parseRawRows(new ByteArrayInputStream(csv.getBytes()));
        CustomMasjidCsvParser.ParsedResult result = CustomMasjidCsvParser.parseWithColumnMapping(
                rows, 1, 0, 1, 2, 3, 4, 5, -1, "Islamic Center");

        Assert.assertNotNull(result);
        Assert.assertEquals("Islamic Center", result.masjidName());
        Assert.assertEquals(1, result.entries().size());

        CustomMasjidTimetableEntry entry = result.entries().get(0);
        Assert.assertEquals("MAY-15", entry.date);
        Assert.assertEquals("05:30", entry.fajr);
        Assert.assertEquals("12:30", entry.dhuhr);
        Assert.assertEquals("16:00", entry.asr);
        Assert.assertEquals("18:45", entry.maghrib);
        Assert.assertEquals("20:15", entry.isha);
    }

    @Test
    public void testOptionalColumnsAllowed() throws Exception {
        String csv = "Date,Fajr\n2025-05-15,05:30\nMAY-16,05:29\n";
        List<String[]> rows = CustomMasjidCsvParser.parseRawRows(new ByteArrayInputStream(csv.getBytes()));
        CustomMasjidCsvParser.ParsedResult result = CustomMasjidCsvParser.parseWithColumnMapping(
                rows, 0, 0, 1, -1, -1, -1, -1, -1, "Custom Timetable Masjid");
        Assert.assertNotNull(result);
        Assert.assertEquals(2, result.entries().size());
        Assert.assertEquals("05:30", result.entries().get(0).fajr);
        Assert.assertNull(result.entries().get(0).dhuhr);
    }

    @Test(expected = CustomMasjidCsvParser.ValidationException.class)
    public void testMissingDateColumnThrowsValidationException() throws Exception {
        String csv = "Fajr,Dhuhr\n05:30,12:30\n";
        List<String[]> rows = CustomMasjidCsvParser.parseRawRows(new ByteArrayInputStream(csv.getBytes()));
        CustomMasjidCsvParser.parseWithColumnMapping(rows, 0, -1, 0, 1, -1, -1, -1, -1, "Test");
    }

    @Test
    public void testOptionalColumnsAndJumaColumnMapping() throws Exception {
        String csv = "Date,Fajr,Juma\nMAY-15,05:30,13:00\nMAY-16,05:29,13:00\n";
        List<String[]> rows = CustomMasjidCsvParser.parseRawRows(new ByteArrayInputStream(csv.getBytes()));
        CustomMasjidCsvParser.ParsedResult result = CustomMasjidCsvParser.parseWithColumnMapping(
                rows, 0, 0, 1, -1, -1, -1, -1, 2, "Test Masjid");

        Assert.assertNotNull(result);
        Assert.assertEquals(2, result.entries().size());
        Assert.assertEquals("13:00", result.entries().get(0).juma);
        Assert.assertEquals("13:00", result.entries().get(1).juma);
    }

    @Test
    public void testCsvExporter() {
        CustomMasjid customMasjid = new CustomMasjid();
        customMasjid.name = "Test Custom Masjid";

        List<CustomMasjidTimetableEntry> entries = new ArrayList<>();
        entries.add(new CustomMasjidTimetableEntry(1, "MAY-15", "05:30", null, "12:30", "16:00", "18:45", "20:15", "13:00"));

        String csv = CustomMasjidCsvExporter.generateCsv(customMasjid, entries);

        Assert.assertTrue(csv.contains("# Name: Test Custom Masjid"));
        Assert.assertTrue(csv.contains("Date,Fajr,Dhuhr,Asr,Maghrib,Isha,Juma"));
        Assert.assertTrue(csv.contains("MAY-15,05:30,12:30,16:00,18:45,20:15,13:00"));
    }

    @Test
    public void testYearAgnosticDateAndNormalization() {
        Assert.assertEquals("MAY-15", CustomMasjidCsvParser.normalizeDate("2025/05/15"));
        Assert.assertEquals("MAY-15", CustomMasjidCsvParser.normalizeDate("MAY-15"));
        Assert.assertEquals("MAY-15", CustomMasjidCsvParser.normalizeDate("15 MAY"));
        Assert.assertEquals("JAN-01", CustomMasjidCsvParser.normalizeDate("JAN1"));
        Assert.assertEquals("JAN-01", CustomMasjidCsvParser.normalizeDate("1-JAN"));
        Assert.assertEquals("17:45", CustomMasjidCsvParser.normalizeTime("5:45 PM"));
        Assert.assertEquals("05:45", CustomMasjidCsvParser.normalizeTime("5:45 AM"));
        Assert.assertEquals("12:30", CustomMasjidCsvParser.normalizeTime("12:30"));
    }
}
