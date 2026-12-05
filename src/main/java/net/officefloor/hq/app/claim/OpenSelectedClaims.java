package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Opens each selected claim in list order (people in list position order, newest claim first within a
 * person), exactly as opening it alone would — numbering it and auditing CLAIM_OPENED then what it moved
 * (ROLLUP, TOTALS). A selected claim that cannot be opened (not on the sheet, dated in a closed period, a
 * status that does not allow it, its period's cap on the person's open claims reached, or an empty note with its due above the note threshold) is left as it is and counted as refused.
 */
public class OpenSelectedClaims {
    public BulkOpenResponse open(@Val BulkOpenRequest body, @PathVariable("sheetId") String sheetId,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, Rollup rollup,
            Audit audit, HttpServletRequest request, SheetRepository sheets, SettingsRepository settings, ClaimLog log,
            RateRepository rates) {
        String sheet = sheetId.trim();
        String user = AuditLine.user(request);
        Set<Long> selected = new HashSet<>();
        int refused = 0;
        for (String raw : body.ids()) {
            try {
                if (!selected.add(Long.parseLong(raw == null ? "" : raw.trim()))) continue;
            } catch (NumberFormatException e) {
                refused++;
            }
        }
        if (settings.isViewer(sheet, user) || sheets.isArchived(sheet)) {
            return new BulkOpenResponse(0, refused + selected.size()); // a viewer, or an archived sheet, changes nothing: every selected claim refused
        }
        List<Claim> all = claims.list(sheet);
        int opened = 0;
        int found = 0;
        for (Person p : people.list(sheet)) {
            for (Claim c : all) {
                if (c.personId() != p.id() || !selected.contains(c.id())) continue;
                found++;
                try {
                    ClosedPeriodGuard.check(sheet, c.dueBy(), periods);
                    Figures before = rollup.figures(sheet);
                    NoteCheck.check(c, claims, people, rates, settings, sheets);
                    Claim now = OpenClaim.openOrReview(c, claims, user, sheets, settings, periods, people, rates);
                    log.record(now, user);
                    ClaimAudit.recordOpened(audit, now, user, people);
                    rollup.record(sheet, user, before);
                    opened++;
                } catch (ClaimInClosedPeriodException | InvalidClaimStatusException e) {
                    refused++;
                }
            }
        }
        refused += selected.size() - found;
        return new BulkOpenResponse(opened, refused);
    }
}
