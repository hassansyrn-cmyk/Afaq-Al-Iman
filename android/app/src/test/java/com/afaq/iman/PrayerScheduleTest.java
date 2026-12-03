package com.afaq.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class PrayerScheduleTest {
    @Test
    public void findNextSkipsPassedPrayerAndChoosesEarliestFutureTarget() {
        List<PrayerSchedule.Entry> entries = Arrays.asList(
            new PrayerSchedule.Entry("Maghrib", 500L),
            new PrayerSchedule.Entry("Fajr", 900L),
            new PrayerSchedule.Entry("Dhuhr", 700L));

        PrayerSchedule.Entry next = PrayerSchedule.findNext(entries, 500L);

        assertEquals("Dhuhr", next.prayer);
        assertEquals(700L, next.target);
    }

    @Test
    public void findNextReturnsNullWhenAllPrayerTargetsHavePassed() {
        List<PrayerSchedule.Entry> entries = Arrays.asList(
            new PrayerSchedule.Entry("Fajr", 100L),
            new PrayerSchedule.Entry("Dhuhr", 200L));

        assertNull(PrayerSchedule.findNext(entries, 200L));
    }

    @Test
    public void findNextReturnsNullForAnEmptySchedule() {
        assertNull(PrayerSchedule.findNext(Collections.<PrayerSchedule.Entry>emptyList(), 0L));
    }
}
