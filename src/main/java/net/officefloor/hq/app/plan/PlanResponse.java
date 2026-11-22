package net.officefloor.hq.app.plan;

/** A plan as the screen receives it. */
public record PlanResponse(String id, String personId, String amount, String start, String every, String end, int generated, String day) {
    public static PlanResponse from(Plan p) {
        return new PlanResponse(Long.toString(p.id()), Long.toString(p.personId()), p.amount().setScale(2).toPlainString(),
                p.start().toString(), p.every() == null ? "" : Integer.toString(p.every()), p.end().toString(), p.generated(),
                p.day() == null ? "" : Integer.toString(p.day()));
    }
}
