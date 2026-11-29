package net.officefloor.hq.app.period;

/**
 * A period as the screen sees it: its name, its from and to dates as yyyy-mm-dd, whether it is closed
 * and, when closed, the due-total fixed then (two decimals; null while open).
 */
public record PeriodResponse(long id, String name, String from, String to, boolean closed, String closedTotal) {

    static PeriodResponse from(Period period) {
        return new PeriodResponse(period.id(), period.name(), period.from().toString(), period.to().toString(),
                period.closed(), period.closedTotal() == null ? null : period.closedTotal().setScale(2).toPlainString());
    }
}
