package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Holds each selected person, in list order (by position), from the from-date (blank: the sheet's today) to the
 * optional to-date exactly as the row's hold does: the hold is stored, then PERSON_HELD and what it moved (ROLLUP,
 * TOTALS) are audited. A to-date before the from-date is refused before anything is written. Ids not of a person
 * on the sheet are passed over. A viewer, or an archived sheet, holds no one: 0, nothing written, as the other
 * bulk actions.
 */
public class HoldSelectedPeople {
    public BulkHoldResponse hold(@Val ValidBulkHold body, @PathVariable("sheetId") String sheetId,
            PersonRepository people, SheetRepository sheets, Rollup rollup, Audit audit, HttpServletRequest request,
            SettingsRepository settings) throws InvalidPersonException {
        String sheet = sheetId.trim();
        String user = AuditLine.user(request);
        if (settings.isViewer(sheet, user) || sheets.isArchived(sheet)) {
            return new BulkHoldResponse(0);
        }
        LocalDate from = body.hold().fromOr(sheets.today(sheet));
        LocalDate to = body.hold().to();
        if (to != null && to.isBefore(from)) {
            throw new InvalidPersonException("The hold's to-date must not be before its from-date.");
        }
        Set<Long> selected = new HashSet<>();
        for (String raw : body.ids()) {
            try {
                selected.add(Long.parseLong(raw == null ? "" : raw.trim()));
            } catch (NumberFormatException e) {
                // not an id: passed over
            }
        }
        Hold hold = new Hold(from, to);
        int held = 0;
        for (Person p : people.list(sheet)) {
            if (!selected.contains(p.id())) continue;
            Figures before = rollup.figures(sheet);
            people.addHold(p.id(), hold);
            audit.record(AuditLine.of("PERSON_HELD", sheet, user, "name=" + p.name(), "from=" + hold.from()));
            rollup.record(sheet, user, before);
            held++;
        }
        return new BulkHoldResponse(held);
    }
}
