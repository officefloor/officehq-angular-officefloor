package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import org.springframework.stereotype.Service;

/**
 * Writes the audit record of each change to a sheet: the event, then {@code sheet=} and {@code by=},
 * then the event's fields. Called only once a change has been stored, so a refused change writes nothing.
 */
@Service
public class SheetAudit {

    /** The request header carrying the signed-in user's name. */
    public static final String USER_HEADER = "X-User";

    private final Audit audit;

    public SheetAudit(Audit audit) {
        this.audit = audit;
    }

    public void personAdded(String sheetId, String user, String name, String grade) {
        record("PERSON_ADDED", sheetId, user, "name=" + name + " grade=" + grade);
    }

    public void personEdited(String sheetId, String user, String name, String grade) {
        record("PERSON_EDITED", sheetId, user, "name=" + name + " grade=" + grade);
    }

    public void rateSet(String sheetId, String user, String grade, BigDecimal rate) {
        record("RATE_SET", sheetId, user, "grade=" + grade + " rate=" + rate.setScale(2).toPlainString());
    }

    public void claimAdded(String sheetId, String user, String person, BigDecimal amount, LocalDate date) {
        record("CLAIM_ADDED", sheetId, user, claimFields(person, amount, date));
    }

    public void claimEdited(String sheetId, String user, String person, BigDecimal amount, LocalDate date) {
        record("CLAIM_EDITED", sheetId, user, claimFields(person, amount, date));
    }

    private static String claimFields(String person, BigDecimal amount, LocalDate date) {
        return "person=" + person + " amount=" + amount.setScale(2).toPlainString() + " date=" + date;
    }

    private void record(String event, String sheetId, String user, String fields) {
        String by = user == null ? "" : user.trim();
        audit.record(event + " sheet=" + sheetId + " by=" + by + " " + fields);
    }
}
