package net.officefloor.hq.app.period;

/**
 * A period of a sheet as the screen shows it: its name, its from and to dates (yyyy-mm-dd, both
 * inclusive), whether it is closed and, once closed or soft-closed, the due-total fixed at closing
 * (else null) and each person's figure, and whether it is soft-closed (its figures fixed while its
 * claims can still change), and its cap on open claims per person (null when none); and, once closed
 * or soft-closed, each person's carried figure fixed at closing (closedCarried); and each person's
 * opening balance for it (the sum of the pasted openings, by person id; absent for none), which adds
 * to their live carried figure; and whether a steward has locked it (a locked period cannot be reopened).
 */
public record Period(String name, String from, String to, boolean closed, String closedTotal,
        java.util.Map<Long, String> closedPeople, boolean soft, Integer cap,
        java.util.Map<Long, String> closedCarried, java.util.Map<Long, String> openings, boolean locked) implements java.io.Serializable {
}
