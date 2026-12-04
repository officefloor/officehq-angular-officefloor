package net.officefloor.hq.app.period;

/** A period as the screen shows it: its id, name and from and to dates (yyyy-mm-dd). */
public record PeriodResponse(String id, String name, String from, String to) {
    public static PeriodResponse from(Period p) {
        return new PeriodResponse(String.valueOf(p.id()), p.name(), p.from().toString(), p.to().toString());
    }
}
