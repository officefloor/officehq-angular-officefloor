package net.officefloor.hq.app.statement;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/statement/cancel: a steward cancels the person's last
 * statement. Every claim it bound becomes live again (a figure an earlier statement bound is not
 * restored); the person's summary then shows the statement before it, or none. Anyone else, or a
 * person with no statement, is refused.
 */
public class CancelStatement {

    public void cancel(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody StatementRequest request, PersonStore people, ClaimStore claims, SettingsStore settings,
            StatementStore statements, Audit audit, Rollup rollup, ObjectResponse<StatementTaken> response)
            throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        synchronized (TakeStatement.LOCK) {
            Person person = people.find(sheet, id);
            if (person == null) throw new InvalidPersonException("No such person on this sheet.");
            if (!Role.STEWARD.equals(settings.role(sheet, user)))
                throw new InvalidPersonException("Only a steward can cancel a statement.");
            String dueTotal = statements.lastDueTotal(sheet, id);
            if (dueTotal == null) throw new InvalidPersonException("This person has no statement to cancel.");
            Rollup.Snapshot before = rollup.snapshot(sheet);
            // Only the last statement can still bind a claim: every bound claim becomes live again.
            for (Claim c : claims.listOf(sheet, id)) {
                if (c.stated()) claims.bind(sheet, c.id(), false, null);
            }
            statements.removeLast(sheet, id);
            audit.change("STATEMENT_CANCELLED", sheet, user, "name=" + person.name(), "due-total=" + dueTotal);
            rollup.audit(sheet, user, before);
            response.send(new StatementTaken(statements.of(sheet, id), claims.listOf(sheet, id)));
        }
    }
}
