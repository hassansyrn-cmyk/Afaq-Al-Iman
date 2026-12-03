package com.afaq.iman;

import java.util.List;

final class PrayerSchedule {
    private PrayerSchedule() {}

    static final class Entry {
        final String prayer;
        final long target;

        Entry(String prayer, long target) {
            this.prayer = prayer;
            this.target = target;
        }
    }

    static Entry findNext(List<Entry> entries, long now) {
        if (entries == null) return null;
        Entry next = null;
        for (Entry entry : entries) {
            if (entry != null && entry.target > now && (next == null || entry.target < next.target)) {
                next = entry;
            }
        }
        return next;
    }
}
