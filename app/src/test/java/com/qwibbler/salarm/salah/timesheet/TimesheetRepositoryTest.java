package com.qwibbler.salarm.salah.timesheet;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TimesheetRepositoryTest {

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
}
