package com.qwibbler.salarm.salah;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class MasjidCustomFieldsTest {

    @Test
    public void testCustomDisplayNameSubtitleAndFooter() {
        Masjid masjid = new Masjid();
        masjid.id = 101L;
        masjid.name = "Original Name";
        masjid.displayName = "Custom Display Name";
        masjid.subtitle = "123 Main Street";
        masjid.footerTextFront = "Duhr at 1:15";
        masjid.footerTextBack = "Mgrb at 6:30";

        MasjidCardRenderer renderer = new MasjidCardRenderer(null);
        MasjidCardData cardData = renderer.generateData(masjid);

        assertNotNull(cardData);
        assertEquals("Custom Display Name", cardData.masjidName);
        assertEquals("123 Main Street", cardData.subtitle);
        assertEquals("Duhr at 1:15", cardData.footerTextFront);
        assertEquals("Mgrb at 6:30", cardData.footerTextBack);
    }

    @Test
    public void testResetToDefaultsBehavior() {
        Masjid masjid = new Masjid();
        masjid.id = 101L;
        masjid.name = "Central Masjid";
        masjid.address = "789 Park Ave";
        masjid.displayName = "Overridden Name";
        masjid.subtitle = "Overridden Subtitle";
        masjid.footerTextFront = "Custom Front";
        masjid.footerTextBack = "Custom Back";

        // Perform reset
        masjid.displayName = null;
        masjid.subtitle = null;
        masjid.footerTextFront = null;
        masjid.footerTextBack = null;

        assertNull(masjid.displayName);
        assertNull(masjid.subtitle);
        assertNull(masjid.footerTextFront);
        assertNull(masjid.footerTextBack);

        MasjidCardRenderer renderer = new MasjidCardRenderer(null);
        MasjidCardData cardData = renderer.generateData(masjid);

        assertNotNull(cardData);
        assertEquals("Central Masjid", cardData.masjidName);
        assertEquals("789 Park Ave", cardData.subtitle);
        assertEquals("", cardData.footerTextFront);
        assertEquals("", cardData.footerTextBack);
    }
}
