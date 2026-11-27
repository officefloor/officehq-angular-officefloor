package net.officefloor.hq.app.sheet;

/**
 * A plan on the sheet: its person, amount (two decimals), start date, every N days, end date and how many claims it
 * has generated so far.
 */
public record PlanResponse(long id, long personId, String amount, String start, int every, String end,
        int generated) {

    static PlanResponse of(SheetStore.Plan p) {
        return new PlanResponse(p.id(), p.personId(), p.amount().toPlainString(), p.start().toString(), p.every(),
                p.end().toString(), p.made().size());
    }
}
