package net.officefloor.hq.app.person;

/** A person on a sheet, as the screen shows it: its id, name, grade (A, B or C), the version
 *  of it that is stored (raised by one on every edit) and the date they are retired from
 *  (yyyy-mm-dd; null when not retired), and whether they are on hold (their OPEN claims then count
 *  in no live total), and the ids of the people they have named as patrons, in the order named. */
public record Person(long id, String name, String grade, long version, String retiredFrom, boolean held,
        java.util.List<Long> patrons) {
}
