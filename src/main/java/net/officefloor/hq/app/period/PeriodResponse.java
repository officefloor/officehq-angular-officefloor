package net.officefloor.hq.app.period;

/**
 * A period as the screen sees it: its name, its from and to dates as yyyy-mm-dd, whether it is closed
 * and, when closed, the due-total fixed then (two decimals; null while open) and each person's
 * due-total for it fixed then, by person id (empty while open), whether a closed period is soft-closed, and its cap on
 * open claims per person (null for none).
 */
public record PeriodResponse(long id, String name, String from, String to, boolean closed, String closedTotal,
        java.util.Map<String, String> personTotals, boolean soft, Integer cap) {

    static PeriodResponse from(Period period) {
        return new PeriodResponse(period.id(), period.name(), period.from().toString(), period.to().toString(),
                period.closed(), period.closedTotal() == null ? null : period.closedTotal().setScale(2).toPlainString(),
                personTotals(period), period.soft(), period.cap());
    }

    private static java.util.Map<String, String> personTotals(Period period) {
        java.util.Map<String, String> totals = new java.util.LinkedHashMap<>();
        period.personTotals().forEach((id, total) -> totals.put(String.valueOf(id), total.setScale(2).toPlainString()));
        return totals;
    }
}
