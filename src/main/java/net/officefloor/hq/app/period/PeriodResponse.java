package net.officefloor.hq.app.period;

/** A period as the screen sees it: its name and its from and to dates as yyyy-mm-dd. */
public record PeriodResponse(long id, String name, String from, String to) {

    static PeriodResponse from(Period period) {
        return new PeriodResponse(period.id(), period.name(), period.from().toString(), period.to().toString());
    }
}
