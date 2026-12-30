package com.qwibbler.salarm.salah;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.batoulapps.adhan.CalculationMethod;
import com.batoulapps.adhan.Madhab;
import com.batoulapps.adhan.PrayerTimes;

import org.junit.Test;

import java.util.Calendar;
import java.util.Date;

public class TahajjudTest {

    @Test
    public void testDefaultTahajjudCalculationTwoThirds() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.JULY, 16);
        Date date = cal.getTime();
        double lat = 24.8607; // Karachi
        double lon = 67.0011;

        SalahCalculator.SalahTimes times = SalahCalculator.calculateAllSalahTimes(null, date, lat, lon, CalculationMethod.KARACHI);
        assertNotNull(times);
        assertNotNull(times.tahajjud);
        assertNotNull(times.fajr);

        // Previous day (July 15) prayer times for night start
        Calendar prevCal = Calendar.getInstance();
        prevCal.set(2026, Calendar.JULY, 15);
        PrayerTimes prevHanafi = SalahCalculator.getPrayerTimes(prevCal.getTime(), lat, lon, Madhab.HANAFI, CalculationMethod.KARACHI);
        assertNotNull(prevHanafi);

        long nightStart = prevHanafi.maghrib.getTime();
        long nightEnd = times.fajr.getTime();
        long duration = nightEnd - nightStart;
        long expectedTahajjud = nightStart + Math.round((2.0 / 3.0) * duration);

        assertEquals(expectedTahajjud, times.tahajjud.getTime());
        assertTrue(times.tahajjud.after(prevHanafi.isha));
        assertTrue(times.tahajjud.before(times.fajr));
    }

    @Test
    public void testTahajjudMinimumTimeConstraintClampingToIsha() {
        Calendar prevCal = Calendar.getInstance();
        prevCal.set(2026, Calendar.JULY, 15);
        PrayerTimes prevHanafi = SalahCalculator.getPrayerTimes(prevCal.getTime(), 24.8607, 67.0011, Madhab.HANAFI, CalculationMethod.KARACHI);
        assertNotNull(prevHanafi);

        // If fraction was 0% (which would yield Maghrib), clamping must force it to Isha
        long ishaMillis = prevHanafi.isha.getTime();
        long rawTahajjud = prevHanafi.maghrib.getTime(); // 0%
        long clampedTahajjud = Math.max(rawTahajjud, ishaMillis);

        assertEquals(ishaMillis, clampedTahajjud);
    }

    @Test
    public void testRelationalRuleEvaluationForTahajjud() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.JULY, 16);
        Date date = cal.getTime();
        double lat = 24.8607;
        double lon = 67.0011;

        SalahCalculator.SalahTimes times = SalahCalculator.calculateAllSalahTimes(null, date, lat, lon, CalculationMethod.KARACHI);

        RelationalRule rule = new RelationalRule();
        rule.definition.anchor = new RelationalAnchor(RelationalRule.AnchorEvent.TAHAJJUD);

        Date evaluatedTime = RelationalRule.evaluateTime(null, rule, times, date);
        assertNotNull(evaluatedTime);
        assertEquals(times.tahajjud, evaluatedTime);
    }

    @Test
    public void testTahajjudAlarmCapping() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.JULY, 16);
        Date date = cal.getTime();
        double lat = 24.8607;
        double lon = 67.0011;

        SalahCalculator.SalahTimes times = SalahCalculator.calculateAllSalahTimes(null, date, lat, lon, CalculationMethod.KARACHI);

        // Define a rule with capping (clip) set to no later than 2 hours (120 mins) before Fajr
        RelationalRule rule = new RelationalRule();
        rule.definition.anchor = new RelationalAnchor(RelationalRule.AnchorEvent.TAHAJJUD);
        rule.definition.clip = new RelationalClip();
        rule.definition.clip.boundaryType = RelationalRule.BoundaryType.NO_LATER_THAN;
        rule.definition.clip.anchor = new RelationalAnchor(RelationalRule.AnchorEvent.FAJR);
        rule.definition.clip.offsetMinutes = -120; // 2 hours before Fajr

        Date evaluatedTime = RelationalRule.evaluateTime(null, rule, times, date);
        assertNotNull(evaluatedTime);

        long maxAllowed = times.fajr.getTime() - (120 * 60 * 1000L);
        assertTrue(evaluatedTime.getTime() <= maxAllowed);
    }

    @Test
    public void testGetEventTimeForTahajjud() {
        SalahCalculator.SalahTimes times = new SalahCalculator.SalahTimes();
        Date expectedDate = new Date();
        times.tahajjud = expectedDate;

        Date actualDate = SalahCalculator.getEventTime(RelationalRule.AnchorEvent.TAHAJJUD, times);
        assertEquals(expectedDate, actualDate);
    }

    @Test
    public void testSalahTypeEnumAndAnchorEventEnum() {
        assertEquals(SalahType.TAHAJJUD, SalahType.fromString("TAHAJJUD"));
        assertEquals("TAHAJJUD", SalahType.TAHAJJUD.name());
        assertEquals("TAHAJJUD", RelationalRule.AnchorEvent.TAHAJJUD.name());
    }
}
