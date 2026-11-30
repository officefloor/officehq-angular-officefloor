package net.officefloor.hq.app.settings;

import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * The values recorded for one dated setting, each from its from-date (yyyy-mm-dd; a null value is a
 * blank recorded from that date), and the sheet's starting value in force before every from-date (null:
 * none).
 */
public final class Dated {

    private final NavigableMap<String, String> values;
    private final String start;

    public Dated(NavigableMap<String, String> values, String start) {
        this.values = values == null ? new TreeMap<>() : values;
        this.start = start;
    }

    /** The value in force on the date (yyyy-mm-dd): the latest from-date on or before it, else the starting value. */
    public String on(String date) {
        if (date == null) {
            return start;
        }
        Map.Entry<String, String> e = values.floorEntry(date);
        return e == null ? start : e.getValue();
    }

    /** The values recorded, by from-date. */
    public NavigableMap<String, String> values() {
        return values;
    }
}
