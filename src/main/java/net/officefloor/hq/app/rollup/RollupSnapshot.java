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

/** The sheet's figures at one moment: each person's (by id, in the order they were added) name,
 *  claimed, due-total and overdue-total, and the sheet's claimed-total, due-total and overdue-total, as shown. */
public record RollupSnapshot(Map<Long, Figures> people, String claimedTotal, String dueTotal, String overdueTotal) {

    /** One person's figures, as shown. */
    public record Figures(String name, String claimed, String dueTotal, String overdueTotal) {

        boolean sameFiguresAs(Figures other) {
            return other != null && Objects.equals(claimed, other.claimed) && Objects.equals(dueTotal, other.dueTotal)
                    && Objects.equals(overdueTotal, other.overdueTotal);
        }
    }

    /** The sheet's figures as the store holds them now. */
    public static RollupSnapshot of(Sheet sheet, PersonRepository people, ClaimRepository claims, RateRepository rates,
            StatementRepository statements) {
        SheetResponse shown = SheetResponse.from(sheet, people.findBySheetIdOrderByIdAsc(sheet.getId()),
                claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId()), rates.findBySheetId(sheet.getId()),
                statements.findBySheetIdOrderByIdAsc(sheet.getId()), List.of());
        Map<Long, Figures> figures = new LinkedHashMap<>();
        for (PersonResponse p : shown.people()) {
            figures.put(p.id(), new Figures(p.name(), p.claimed(), p.dueTotal(), p.overdueTotal()));
        }
        return new RollupSnapshot(figures, shown.claimedTotal(), shown.dueTotal(), shown.overdueTotal());
    }
}
