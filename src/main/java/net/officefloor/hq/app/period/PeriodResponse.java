package net.officefloor.hq.app.period;

/** A period as the screen receives it; {@code closedTotal} is the due-total fixed at closing (null while open). */
public record PeriodResponse(String name, String from, String to, boolean closed, String closedTotal) {
    public static PeriodResponse from(Period p) {
        return new PeriodResponse(p.name(), p.from().toString(), p.to().toString(), p.closed(),
                p.closedTotal() == null ? null : p.closedTotal().toPlainString());
    }
}
