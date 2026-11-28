package com.qwibbler.salarm.salah;

import static org.junit.Assert.assertNotNull;

import com.batoulapps.adhan.CalculationMethod;
import com.batoulapps.adhan.CalculationParameters;
import com.batoulapps.adhan.HighLatitudeRule;
import com.batoulapps.adhan.Madhab;
import com.batoulapps.adhan.PrayerTimes;

import org.junit.Assert;
import org.junit.Test;

import java.util.Calendar;
import java.util.Date;

public class SalahCalculatorTest {

    @Test
    public void testGetPrayerTimes() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.JULY, 16);
        Date date = cal.getTime();
        double lat = 24.8607; // Karachi
        double lon = 67.0011;

        PrayerTimes times = SalahCalculator.getPrayerTimes(date, lat, lon, Madhab.HANAFI, CalculationMethod.KARACHI);

        assertNotNull(times);
        assertNotNull(times.fajr);
        assertNotNull(times.dhuhr);
        assertNotNull(times.asr);
        assertNotNull(times.maghrib);
        assertNotNull(times.isha);
    }

    @Test
    public void testCalculateAllTimes() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.JULY, 16);
        Date date = cal.getTime();
        double lat = 24.8607;
        double lon = 67.0011;

        SalahCalculator.SalahTimes times = SalahCalculator.calculateAllSalahTimes(date, lat, lon, CalculationMethod.KARACHI);

        assertNotNull(times);
        assertNotNull(times.fajr);
        assertNotNull(times.asrHanafi);
        assertNotNull(times.asrShafi);
    }

    @Test
    public void testEvaluateJumaWithIgnoreJumaDayCheck() {
        // Wednesday July 15, 2026
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.JULY, 15);
        Date date = cal.getTime();

        MasjidEvent event = new MasjidEvent();
        event.salahType = "JUMA";
        event.definition = new RelationalDefinition();
        event.definition.isFixedTime = true;
        event.definition.fixedHour = 13;
        event.definition.fixedMinute = 30;

        SalahCalculator.SalahTimes times = SalahCalculator.calculateAllSalahTimes(date, 24.8607, 67.0011, CalculationMethod.KARACHI);

        long resultWithCheck = SalahCalculator.evaluateMasjidEvent(null, event, times, date, false);
        Assert.assertEquals(0, resultWithCheck);

        long resultIgnoreCheck = SalahCalculator.evaluateMasjidEvent(null, event, times, date, true);
        Assert.assertTrue(resultIgnoreCheck > 0);
    }

    @Test
    public void testEvaluateUndefinedMasjidEventReturnsZeroWithoutCrashing() {
        Calendar cal = Calendar.getInstance();
        Date date = cal.getTime();
        SalahCalculator.SalahTimes times = SalahCalculator.calculateAllSalahTimes(date, 24.8607, 67.0011, CalculationMethod.KARACHI);

        // Null event
        Assert.assertEquals(0, SalahCalculator.evaluateMasjidEvent(null, null, times, date, true));

        // Event with null definition
        MasjidEvent eventWithNullDef = new MasjidEvent();
        eventWithNullDef.definition = null;
        Assert.assertEquals(0, SalahCalculator.evaluateMasjidEvent(null, eventWithNullDef, times, date, true));

        // Event with empty definition
        MasjidEvent eventWithEmptyDef = new MasjidEvent();
        eventWithEmptyDef.definition = new RelationalDefinition();
        eventWithEmptyDef.definition.anchor = null;
        Assert.assertEquals(0, SalahCalculator.evaluateMasjidEvent(null, eventWithEmptyDef, times, date, true));
    }

    @Test
    public void testCalculationMethodAngleSummaries() {
        Assert.assertEquals("Fajr: 18°, Isha: 18°", SalahUtils.getAngleSummary(null, CalculationMethod.KARACHI));
        Assert.assertEquals("Fajr: 18°, Isha: 17°", SalahUtils.getAngleSummary(null, CalculationMethod.MUSLIM_WORLD_LEAGUE));
        Assert.assertEquals("Fajr: 15°, Isha: 15°", SalahUtils.getAngleSummary(null, CalculationMethod.NORTH_AMERICA));
        Assert.assertEquals("Fajr: 19.5°, Isha: 17.5°", SalahUtils.getAngleSummary(null, CalculationMethod.EGYPTIAN));
        Assert.assertEquals("Fajr: 18.5°, Isha: 90 min", SalahUtils.getAngleSummary(null, CalculationMethod.UMM_AL_QURA));
        Assert.assertEquals("Fajr: 18°, Isha: 18°", SalahUtils.getAngleSummary(null, CalculationMethod.OTHER));
    }

    @Test
    public void testCustomCalculationMethodTimes() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.JULY, 16);
        Date date = cal.getTime();

        PrayerTimes customTimes = SalahCalculator.getPrayerTimes(date, 24.8607, 67.0011, Madhab.HANAFI, CalculationMethod.OTHER);
        assertNotNull(customTimes);
    }

    @Test
    public void testCustomCalcMethodEncodingAndDecoding() {
        String encodedDegree = SalahUtils.encodeCustomCalcMethod(18.0, 18.0, 0);
        Assert.assertEquals("f18i18d", encodedDegree);

        SalahUtils.CustomCalcParams parsedDegree = SalahUtils.parseCustomCalcMethod("f18i18d");
        assertNotNull(parsedDegree);
        Assert.assertEquals(18.0, parsedDegree.fajrAngle, 0.001);
        Assert.assertEquals(18.0, parsedDegree.ishaAngle, 0.001);
        Assert.assertEquals(0, parsedDegree.ishaInterval);

        String encodedInterval = SalahUtils.encodeCustomCalcMethod(20.8, 18.0, 90);
        Assert.assertEquals("f20.8i90s", encodedInterval);

        SalahUtils.CustomCalcParams parsedInterval = SalahUtils.parseCustomCalcMethod("f20.8i90s");
        assertNotNull(parsedInterval);
        Assert.assertEquals(20.8, parsedInterval.fajrAngle, 0.001);
        Assert.assertEquals(90, parsedInterval.ishaInterval);

        String summary = SalahUtils.getAngleSummary(null, CalculationMethod.OTHER, "f20.8i90s");
        Assert.assertEquals("Fajr: 20.8°, Isha: 90 min", summary);
    }

    @Test
    public void testHighLatitudeRuleSummariesAndParameters() {
        Assert.assertEquals("Middle of the Night", SalahUtils.getHighLatitudeRuleDisplayName(null, HighLatitudeRule.MIDDLE_OF_THE_NIGHT));
        Assert.assertEquals("Seventh of the Night", SalahUtils.getHighLatitudeRuleDisplayName(null, HighLatitudeRule.SEVENTH_OF_THE_NIGHT));
        Assert.assertEquals("Twilight Angle", SalahUtils.getHighLatitudeRuleDisplayName(null, HighLatitudeRule.TWILIGHT_ANGLE));

        Assert.assertEquals("Auto (Middle of the Night)", SalahUtils.getHighLatitudeRuleSummary(null, CalculationMethod.KARACHI));
        Assert.assertEquals("Auto (Seasonal)", SalahUtils.getHighLatitudeRuleSummary(null, CalculationMethod.MOON_SIGHTING_COMMITTEE));

        CalculationParameters params = SalahUtils.getCalculationParameters(null, CalculationMethod.KARACHI, null);
        assertNotNull(params);
        Assert.assertEquals(HighLatitudeRule.MIDDLE_OF_THE_NIGHT, params.highLatitudeRule);
    }
}
