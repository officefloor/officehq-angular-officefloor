package net.officefloor.hq.app.period;

/**
 * A period of a sheet as the screen shows it: its name, its from and to dates (yyyy-mm-dd, both
 * inclusive), whether it is closed and, once closed, the due-total fixed at closing (else null).
 */
public record Period(String name, String from, String to, boolean closed, String closedTotal,
        java.util.Map<Long, String> closedPeople) {
}
