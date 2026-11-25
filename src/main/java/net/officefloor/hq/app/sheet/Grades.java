package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * The grades of the people of a sheet: per person, each grade keyed by the date it applies from
 * ({@link LocalDate#MIN} for the first grade the person was given, which applies from the beginning of time).
 */
public final class Grades {
    private final Map<Long, NavigableMap<LocalDate, String>> byPerson = new HashMap<>();

    void put(long personId, LocalDate from, String grade) {
        byPerson.computeIfAbsent(personId, p -> new TreeMap<>()).put(from == null ? LocalDate.MIN : from, grade);
    }

    /** The person's grade in force on the date: the one with the latest from-date on or before it; null when none. */
    public String on(long personId, LocalDate date) {
        NavigableMap<LocalDate, String> grades = byPerson.get(personId);
        if (grades == null) {
            return null;
        }
        Map.Entry<LocalDate, String> e = grades.floorEntry(date);
        return e == null ? null : e.getValue();
    }
}
