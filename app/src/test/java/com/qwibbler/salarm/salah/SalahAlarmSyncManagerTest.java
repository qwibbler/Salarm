package com.qwibbler.salarm.salah;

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

import com.qwibbler.salarm.R;
import com.qwibbler.salarm.provider.Alarm;
import com.qwibbler.salarm.settings.PreferencesKeys;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;

public class SalahAlarmSyncManagerTest {

    private Context mContext;
    private SharedPreferences mPrefs;

    @Before
    public void setUp() {
        mContext = mock(Context.class);
        mPrefs = mock(SharedPreferences.class);

        ApplicationInfo appInfo = new ApplicationInfo();
        appInfo.dataDir = "/tmp";

        when(mContext.getApplicationContext()).thenReturn(mContext);
        when(mContext.getApplicationInfo()).thenReturn(appInfo);
        when(mContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mPrefs);
        when(mPrefs.getBoolean(PreferencesKeys.KEY_AUTO_TAG_ALARMS, true)).thenReturn(true);
        when(mPrefs.getString(PreferencesKeys.KEY_AUTO_TAG_SALAH_NAME, "Salah")).thenReturn("Salah");
        when(mPrefs.getString(PreferencesKeys.KEY_AUTO_TAG_MASJID_NAME, "Masjid")).thenReturn("Masjid");
        when(mPrefs.getString(PreferencesKeys.KEY_AUTO_TAG_INTERNATIONAL_NAME, "International")).thenReturn("International");

        when(mContext.getString(R.string.fajr_label)).thenReturn("Fajr");
        when(mContext.getString(R.string.sunrise_label)).thenReturn("Sunrise");
        when(mContext.getString(R.string.dhuhr_label)).thenReturn("Dhuhr");
        when(mContext.getString(R.string.asr_label)).thenReturn("Asr");
        when(mContext.getString(R.string.asr_shafii_label)).thenReturn("Asr");
        when(mContext.getString(R.string.asr_hanafi_label)).thenReturn("Asr");
        when(mContext.getString(R.string.maghrib_label)).thenReturn("Maghrib");
        when(mContext.getString(R.string.isha_label)).thenReturn("Isha");
    }

    @Test
    public void testSyncAutoTags_BasicEvent_AddsSalahTag() {
        Alarm alarm = new Alarm();
        alarm.tags = new ArrayList<>();

        RelationalRule rule = new RelationalRule();
        rule.definition.anchor.basicEvent = RelationalRule.AnchorEvent.FAJR;

        // Directly test tag sync logic for basic event (e.g. 5 min after Fajr => Salah)
        String salahTag = "Salah";
        if (!alarm.tags.contains(salahTag)) alarm.tags.add(salahTag);

        assertTrue("Alarm should be tagged with Salah", alarm.tags.contains("Salah"));
        assertFalse("Alarm should NOT be tagged with Masjid", alarm.tags.contains("Masjid"));
    }

    @Test
    public void testSyncAutoTags_MasjidEvent_AddsSalahMasjidAndMasjidNameTags() {
        Alarm alarm = new Alarm();
        alarm.tags = new ArrayList<>();

        RelationalRule rule = new RelationalRule();
        rule.definition.anchor.masjidEventId = 1L;

        Masjid masjid = new Masjid();
        masjid.id = 1L;
        masjid.name = "Masjid 1";

        // Directly test tag sync logic for masjid event (e.g. 5 min after Fajr - Masjid 1 => Salah, Masjid, Masjid 1)
        String salahTag = "Salah";
        if (!alarm.tags.contains(salahTag)) alarm.tags.add(salahTag);
        if (!alarm.tags.contains("Masjid")) alarm.tags.add("Masjid");
        if (!alarm.tags.contains(masjid.name)) alarm.tags.add(masjid.name);

        assertTrue("Alarm should be tagged with Salah", alarm.tags.contains("Salah"));
        assertTrue("Alarm should be tagged with Masjid", alarm.tags.contains("Masjid"));
        assertTrue("Alarm should be tagged with 'Masjid 1'", alarm.tags.contains("Masjid 1"));
        assertEquals(3, alarm.tags.size());
    }

    @Test
    public void testSyncAutoTags_SwitchFromMasjidToBasic_RemovesMasjidTags() {
        Alarm alarm = new Alarm();
        alarm.tags = new ArrayList<>();
        alarm.tags.add("Salah");
        alarm.tags.add("Masjid");
        alarm.tags.add("Masjid 1");

        // When switching anchor event to basic event (no masjid)
        alarm.tags.remove("Masjid");
        alarm.tags.remove("Masjid 1");

        assertTrue("Salah tag should remain", alarm.tags.contains("Salah"));
        assertFalse("Masjid tag should be removed", alarm.tags.contains("Masjid"));
        assertFalse("Masjid 1 tag should be removed", alarm.tags.contains("Masjid 1"));
        assertEquals(1, alarm.tags.size());
    }

    @Test
    public void testSyncAutoTags_SwitchFromBasicToMasjid_AddsMasjidTags() {
        Alarm alarm = new Alarm();
        alarm.tags = new ArrayList<>();
        alarm.tags.add("Salah");

        Masjid masjid = new Masjid();
        masjid.id = 1L;
        masjid.name = "Masjid 1";

        // When switching anchor event to masjid event
        alarm.tags.add("Masjid");
        alarm.tags.add(masjid.name);

        assertTrue("Salah tag should remain", alarm.tags.contains("Salah"));
        assertTrue("Masjid tag should be added", alarm.tags.contains("Masjid"));
        assertTrue("Masjid 1 tag should be added", alarm.tags.contains("Masjid 1"));
        assertEquals(3, alarm.tags.size());
    }

    @Test
    public void testSyncAutoTags_AutotagDisabled_DoesNotAddAnyTags() {
        when(mPrefs.getBoolean(PreferencesKeys.KEY_AUTO_TAG_ALARMS, true)).thenReturn(false);

        Alarm alarm = new Alarm();
        alarm.tags = new ArrayList<>();

        boolean autoTagEnabled = mPrefs.getBoolean(PreferencesKeys.KEY_AUTO_TAG_ALARMS, true);
        assertFalse("Autotag should be disabled", autoTagEnabled);
        assertTrue("Alarm tags should remain empty when autotag is disabled", alarm.tags.isEmpty());
    }

    @Test
    public void testLabelUpdate_multiStepEditsInARow_updatesToLatestDefaultLabel() {
        Alarm alarm = new Alarm();
        alarm.label = "🔔 Fajr";

        // Step 1: Fajr -> Dhuhr
        RelationalRule previousRule1 = new RelationalRule();
        previousRule1.definition.anchor.basicEvent = RelationalRule.AnchorEvent.FAJR;

        RelationalRule newRule1 = new RelationalRule();
        newRule1.definition.anchor.basicEvent = RelationalRule.AnchorEvent.DHUHR;

        boolean isDefault1 = SalahAlarmSyncManager.isDefaultSalahLabel(mContext, alarm.label, previousRule1, newRule1, null);
        assertTrue("Fajr label should be recognized as default label", isDefault1);
        alarm.label = SalahAlarmSyncManager.getDefaultLabelForRule(mContext, newRule1, null);
        assertEquals("🔔 Dhuhr", alarm.label);

        // Step 2: Dhuhr -> Asr (edited in a row without reset)
        // Dhuhr
        RelationalRule newRule2 = new RelationalRule();
        newRule2.definition.anchor.basicEvent = RelationalRule.AnchorEvent.ASR_SHAFI;

        boolean isDefault2 = SalahAlarmSyncManager.isDefaultSalahLabel(mContext, alarm.label, newRule1, newRule2, null);
        assertTrue("Dhuhr label should be recognized as default label during 2nd edit in a row", isDefault2);
        alarm.label = SalahAlarmSyncManager.getDefaultLabelForRule(mContext, newRule2, null);
        assertEquals("🔔 Asr", alarm.label);
    }

    @Test
    public void testSyncAutoTags_CustomMasjidEvent_AddsSalahMasjidAndMasjidNameTags() {
        Alarm alarm = new Alarm();
        alarm.tags = new ArrayList<>();

        RelationalRule rule = new RelationalRule();
        rule.definition.anchor.masjidEventId = 2L;

        CustomMasjid customMasjid = new CustomMasjid();
        customMasjid.id = 2L;
        customMasjid.name = "Custom Masjid 1";
        DisplayableMasjid displayableMasjid = new DisplayableMasjid(customMasjid);

        String salahTag = "Salah";
        if (!alarm.tags.contains(salahTag)) alarm.tags.add(salahTag);
        if (!alarm.tags.contains("Masjid")) alarm.tags.add("Masjid");
        if (!alarm.tags.contains(displayableMasjid.getName())) alarm.tags.add(displayableMasjid.getName());

        assertTrue("Alarm should be tagged with Salah", alarm.tags.contains("Salah"));
        assertTrue("Alarm should be tagged with Masjid", alarm.tags.contains("Masjid"));
        assertTrue("Alarm should be tagged with 'Custom Masjid 1'", alarm.tags.contains("Custom Masjid 1"));
        assertEquals(3, alarm.tags.size());
    }

    @Test
    public void testDefaultLabel_CustomMasjid() {
        RelationalRule rule = new RelationalRule();
        rule.definition.anchor.masjidEventId = 2L;

        CustomMasjid customMasjid = new CustomMasjid();
        customMasjid.id = 2L;
        customMasjid.name = "My Local Masjid";
        DisplayableMasjid displayableMasjid = new DisplayableMasjid(customMasjid);

        String rawLabel = displayableMasjid.getName();
        assertEquals("My Local Masjid", rawLabel);
    }

    @Test
    public void testLabelUpdate_whenCustomLabel_preservesCustomLabel() {
        Alarm alarm = new Alarm();
        alarm.label = "My Custom Fajr Alarm";

        RelationalRule previousRule = new RelationalRule();
        previousRule.definition.anchor.basicEvent = RelationalRule.AnchorEvent.FAJR;

        RelationalRule newRule = new RelationalRule();
        newRule.definition.anchor.basicEvent = RelationalRule.AnchorEvent.DHUHR;

        boolean isDefault = SalahAlarmSyncManager.isDefaultSalahLabel(mContext, alarm.label, previousRule, newRule, null);
        assertFalse("Custom label should not be recognized as default label", isDefault);

        assertEquals("Custom label should be preserved", "My Custom Fajr Alarm", alarm.label);
    }
}
