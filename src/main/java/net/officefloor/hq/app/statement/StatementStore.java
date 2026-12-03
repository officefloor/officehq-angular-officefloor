package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.stereotype.Service;

/**
 * Takes a person's statement: records their due-total now and binds each claim of theirs that counts
 * to the figure it has now; every other claim of theirs is unbound (live again).
 */
@Service
public class StatementStore {

    static final String NO_PERSON = "No such person on this sheet.";

    /** A statement taken: the result to show, its due-total (null = n/a) and how many claims it bound. */
    public record Taken(StatementResult result, BigDecimal dueTotal, int claims) {
    }

    private final PersonStore people;
    private final ClaimStore claims;
    private final SheetStore sheets;
    private final SettingsStore settings;

    public StatementStore(PersonStore people, ClaimStore claims, SheetStore sheets, SettingsStore settings) {
        this.settings = settings;
        this.people = people;
        this.claims = claims;
        this.sheets = sheets;
    }

    public Taken take(String sheetId, long personId) throws InvalidSheetRequestException {
        Person person = people.lockForStatement(sheetId, personId);
        if (person == null) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        LocalDate today = sheets.today(sheetId);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean anyFigure = false;
        int counted = 0;
        for (Claim c : claims.listOfPerson(sheetId, personId)) {
            if (ClaimStatus.counts(c, person, today.toString())) {
                // the statement binds the figure under the late charge; its total shows the charge too
                BigDecimal figure = claims.figure(sheetId, c);
                BigDecimal shown = claims.shown(sheetId, c);
                if (shown != null) {
                    total = total.add(shown);
                    anyFigure = true;
                }
                claims.bind(sheetId, c.id(), true, figure);
                counted++;
            } else {
                claims.bind(sheetId, c.id(), false, null);
            }
        }
        // n/a when the grade in force today has no rate today and no counted claim has a figure
        BigDecimal dueTotal = anyFigure || claims.hasRate(sheetId, personId, today)
                ? SettingsStore.capped(total, settings.cap(sheetId)) : null; // at most the cap
        Person now = people.recordStatement(sheetId, person, dueTotal, today);
        return new Taken(new StatementResult(now, claims.listOfPerson(sheetId, personId)), dueTotal, counted);
    }

    /** A statement cancelled: the result to show and the cancelled statement's due-total (null = n/a). */
    public record Cancelled(StatementResult result, BigDecimal dueTotal) {
    }

    /**
     * Cancel the person's last statement: the claims it bound become live again (a figure bound by a
     * statement before it is not restored), and the person shows the statement before it (or none).
     * Refused, writing nothing, when the person has no statement.
     */
    public Cancelled cancel(String sheetId, long personId) throws InvalidSheetRequestException {
        Person person = people.lockForStatement(sheetId, personId);
        if (person == null) {
            throw new InvalidSheetRequestException(NO_PERSON);
        }
        if (person.statementCount() <= 0) {
            throw new InvalidSheetRequestException(person.name() + " has no statement to cancel.");
        }
        BigDecimal dueTotal = person.statedTotal() == null ? null : new BigDecimal(person.statedTotal());
        claims.unbindPerson(sheetId, personId);
        Person now = people.cancelStatement(sheetId, person);
        return new Cancelled(new StatementResult(now, claims.listOfPerson(sheetId, personId)), dueTotal);
    }
}
