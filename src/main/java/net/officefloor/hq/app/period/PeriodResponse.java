package net.officefloor.hq.app.period;

/** A period as the screen receives it. */
public record PeriodResponse(String name, String from, String to) {
    public static PeriodResponse from(Period p) {
        return new PeriodResponse(p.name(), p.from().toString(), p.to().toString());
    }
}
