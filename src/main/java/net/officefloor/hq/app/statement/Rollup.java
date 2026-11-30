package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/**
 * The figures of a sheet as the screen shows them — each person's claimed and due-total, and the
 * sheet's claimed-total and due-total — taken before a change so that, after the change's own audit
 * lines, a ROLLUP line is written for each person whose figures moved (in the order they were added)
 * and a TOTALS line when the sheet's totals moved.
 */
@Service
public class Rollup {

    /** A person's figures: claimed and due-total ("n/a" when none). */
    record Figures(String name, String claimed, String dueTotal) {
    }

    /** The figures of every person on a sheet, by id in the order they were added, and the sheet's totals. */
    public record Snapshot(Map<Long, Figures> people, String claimedTotal, String dueTotal) {
    }

    private final SheetRepository sheets;
    private final PersonRepository people;
    private final ClaimRepository claims;
    private final RateRepository rates;
    private final Audit audit;
    private final SettingsRepository settings;

    public Rollup(SheetRepository sheets, PersonRepository people, ClaimRepository claims, RateRepository rates,
            Audit audit, SettingsRepository settings) {
        this.settings = settings;
        this.sheets = sheets;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.audit = audit;
    }

    /** The sheet's figures as stored now. */
    public Snapshot take(String sheetId) {
        String today = sheets.today(sheetId).map(Object::toString).orElse(null);
        Dues dues = new Dues(rates.list(sheetId), settings.floor(sheetId), settings.late(sheetId, sheets.today(sheetId).orElse(null)), claims.numberDates(sheetId));
        BigDecimal cap = settings.cap(sheetId).orElse(null);
        List<ClaimResponse> all = claims.list(sheetId);
        Map<Long, Figures> figures = new LinkedHashMap<>();
        BigDecimal claimedTotal = BigDecimal.ZERO.setScale(2);
        BigDecimal dueTotal = BigDecimal.ZERO.setScale(2);
        for (PersonResponse p : people.list(sheetId)) {
            List<ClaimResponse> mine = new ArrayList<>();
            BigDecimal claimed = BigDecimal.ZERO.setScale(2);
            for (ClaimResponse c : all) {
                if (c.personId() == p.id() && Dues.live(c, p.holds())) {
                    mine.add(c);
                    claimed = claimed.add(new BigDecimal(c.amount()));
                }
            }
            BigDecimal due = today == null ? null : Dues.capped(dues.dueTotal(mine, p.grades(), today), cap);
            claimedTotal = claimedTotal.add(claimed);
            if (due != null) {
                dueTotal = dueTotal.add(due);
            }
            figures.put(p.id(), new Figures(p.name(), claimed.toPlainString(),
                    due == null ? "n/a" : due.toPlainString()));
        }
        return new Snapshot(figures, claimedTotal.toPlainString(), dueTotal.toPlainString());
    }

    /** Record the figures that moved since {@code before}, by the given user. */
    public void record(String sheetId, String user, Snapshot before) {
        Snapshot after = take(sheetId);
        for (Map.Entry<Long, Figures> e : after.people().entrySet()) {
            Figures now = e.getValue();
            Figures was = before.people().get(e.getKey());
            if (was == null || !was.claimed().equals(now.claimed()) || !was.dueTotal().equals(now.dueTotal())) {
                audit.change("ROLLUP", sheetId, user, "person=" + now.name(), "claimed=" + now.claimed(),
                        "due-total=" + now.dueTotal());
            }
        }
        if (!Objects.equals(before.claimedTotal(), after.claimedTotal())
                || !Objects.equals(before.dueTotal(), after.dueTotal())) {
            audit.change("TOTALS", sheetId, user, "claimed-total=" + after.claimedTotal(),
                    "due-total=" + after.dueTotal());
        }
    }
}
