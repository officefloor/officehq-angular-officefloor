package net.officefloor.hq.app.period;

/**
 * A period as the screen sees it: its name, its from and to dates as yyyy-mm-dd, whether it is closed
 * and, when closed, the due-total fixed then (two decimals; null while open) and each person's
 * due-total for it fixed then, by person id (empty while open), each person's carried figure fixed then, whether a closed period is soft-closed, and its cap on
 * open claims per person (null for none), and each person's opening balance for it, by person id (counted in
 * the live carried figure while open), and whether it is locked (a locked period cannot be reopened), and the
 * count of claims belonging to it (those whose due-by falls inside it), VOID and DELETED claims left out.
 */
public record PeriodResponse(long id, String name, String from, String to, boolean closed, String closedTotal,
        java.util.Map<String, String> personTotals, boolean soft, Integer cap, java.util.Map<String, String> personCarried,
        java.util.Map<String, String> personOpening, boolean locked, int claimsCount) {

    static PeriodResponse from(Period period, boolean locked, int claimsCount) {
        return from(period, java.util.Map.of(), locked, claimsCount);
    }

    static PeriodResponse from(Period period, java.util.Map<Long, java.math.BigDecimal> openings, boolean locked,
            int claimsCount) {
        return new PeriodResponse(period.id(), period.name(), period.from().toString(), period.to().toString(),
                period.closed(), period.closedTotal() == null ? null : period.closedTotal().setScale(2).toPlainString(),
                figures(period.personTotals()), period.soft(), period.cap(), figures(period.personCarried()), figures(openings), locked, claimsCount);
    }

    private static java.util.Map<String, String> figures(java.util.Map<Long, java.math.BigDecimal> fixed) {
        java.util.Map<String, String> totals = new java.util.LinkedHashMap<>();
        fixed.forEach((id, total) -> totals.put(String.valueOf(id), total.setScale(2).toPlainString()));
        return totals;
    }
}
