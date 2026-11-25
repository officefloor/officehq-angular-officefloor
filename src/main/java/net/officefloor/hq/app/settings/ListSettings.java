package net.officefloor.hq.app.settings;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/settings: the sheet's clerk limit and roles. */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId,
            @org.springframework.web.bind.annotation.RequestParam(value = "asOf", required = false) String asOf,
            net.officefloor.hq.app.statement.SheetHistory history, SettingsStore store,
            ObjectResponse<Settings> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        java.time.LocalDate on = net.officefloor.hq.app.statement.SheetHistory.asOfParam(asOf);
        if (on == null) {
            response.send(store.get(sheet));
            return;
        }
        // The parent sheet, the fiscal start month, the alert threshold, the escalation gap, the review SLA, the pending SLA, the proof kinds, the score thresholds, the score log and the max open claims are not dated: the one set now shows on every date.
        Settings s = history.view(sheet, on).settings();
        String parent = store.parent(sheet);
        response.send(new Settings(s.clerkLimit(), s.roles(), s.floor(), s.terms(), s.latePct(), s.policyDate(),
                s.periodNumberingFrom(), s.gradeTerms(), s.cap(), s.dated(), s.permissions(), s.graceDays(),
                s.delegations(), s.entryDate(), s.pot(), parent == null ? "" : parent, store.fiscalStartMonth(sheet),
                store.get(sheet).alertThreshold(), store.get(sheet).escalateAfter(), store.get(sheet).reviewSla(),
                store.get(sheet).proofKinds(), store.get(sheet).defaultGrade(),
                store.get(sheet).scoreMid(), store.get(sheet).scoreHigh(), store.get(sheet).scoreLog(), store.get(sheet).maxOpen(),
                store.get(sheet).pendingSla(), s.policyVersions()));
    }
}
