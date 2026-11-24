package net.officefloor.hq.app.rollup;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetResponse;
import net.officefloor.hq.app.statement.StatementRepository;

/** The sheet's figures at one moment: each person's (in list order, by position) name,
 *  claimed, due-total and overdue-total, and the sheet's claimed-total, due-total and overdue-total, as shown. */
public record RollupSnapshot(Map<Long, Figures> people, String claimedTotal, String dueTotal, String overdueTotal) {

    /** One person's figures, as shown. */
    public record Figures(String name, String claimed, String dueTotal, String overdueTotal, String score) {

        public Figures(String name, String claimed, String dueTotal, String overdueTotal) {
            this(name, claimed, dueTotal, overdueTotal, "");
        }

        boolean sameFiguresAs(Figures other) {
            return other != null && Objects.equals(claimed, other.claimed) && Objects.equals(dueTotal, other.dueTotal)
                    && Objects.equals(overdueTotal, other.overdueTotal);
        }
    }

    /** The sheet's figures as the store holds them now. */
    public static RollupSnapshot of(Sheet sheet, PersonRepository people, ClaimRepository claims, RateRepository rates,
            StatementRepository statements) {
        SheetResponse shown = SheetResponse.from(sheet, people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId()),
                claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()), rates.findInForce(sheet.getId()),
                statements.findBySheetIdOrderByIdAsc(sheet.getId()), List.of());
        Map<Long, Figures> figures = new LinkedHashMap<>();
        for (PersonResponse p : shown.people()) {
            figures.put(p.id(), new Figures(p.name(), p.claimed(), p.dueTotal(), p.overdueTotal(), scoreOf(p.scoreSettledTotal(), p.overdueCount())));
        }
        return new RollupSnapshot(figures, shown.claimedTotal(), shown.dueTotal(), shown.overdueTotal());
    }

    /** A person's score, as shown: settled figures of SETTLED claims that correct nothing / 100, minus 5 per overdue counting claim, rounded half
     *  to even to a whole number ("" when the settled-total is not a number). */
    public static String scoreOf(String settledTotal, int overdueCount) {
        java.math.BigDecimal settled;
        try {
            settled = new java.math.BigDecimal(settledTotal == null ? "" : settledTotal.trim());
        } catch (NumberFormatException e) {
            return "";
        }
        java.math.BigDecimal score = settled.movePointLeft(2).subtract(java.math.BigDecimal.valueOf(5L * overdueCount))
                .setScale(0, java.math.RoundingMode.HALF_EVEN);
        return score.toBigInteger().toString();
    }
}
