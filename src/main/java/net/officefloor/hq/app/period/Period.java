package net.officefloor.hq.app.period;

/**
 * A period of a sheet as the screen shows it: its name, its from and to dates (yyyy-mm-dd, both
 * inclusive), whether it is closed and, once closed or soft-closed, the due-total fixed at closing
 * (else null) and each person's figure, and whether it is soft-closed (its figures fixed while its
 * claims can still change), and its cap on open claims per person (null when none).
 */
public record Period(String name, String from, String to, boolean closed, String closedTotal,
        java.util.Map<Long, String> closedPeople, boolean soft, Integer cap) implements java.io.Serializable {
}
