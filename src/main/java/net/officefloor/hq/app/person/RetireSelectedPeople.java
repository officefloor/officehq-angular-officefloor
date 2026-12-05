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
 * Retires each selected person, in list order (by position), from the from-date (blank: the sheet's today) exactly
 * as the row's retire does: the retirement is stored, then PERSON_RETIRED and what it moved (ROLLUP, TOTALS) are
 * audited. Ids not of a person on the sheet are passed over. A viewer, or an archived sheet, retires no one: 0,
 * nothing written, as the other bulk actions.
 */
public class RetireSelectedPeople {
    public BulkRetireResponse retire(@Val BulkRetireRequest body, @PathVariable("sheetId") String sheetId,
            PersonRepository people, SheetRepository sheets, Rollup rollup, Audit audit, HttpServletRequest request,
            SettingsRepository settings) {
        String sheet = sheetId.trim();
        String user = AuditLine.user(request);
        if (settings.isViewer(sheet, user) || sheets.isArchived(sheet)) {
            return new BulkRetireResponse(0);
        }
        Set<Long> selected = new HashSet<>();
        for (String raw : body.ids()) {
            try {
                selected.add(Long.parseLong(raw == null ? "" : raw.trim()));
            } catch (NumberFormatException e) {
                // not an id: passed over
            }
        }
        LocalDate from = body.from().isEmpty() ? sheets.today(sheet) : LocalDate.parse(body.from());
        int retired = 0;
        for (Person p : people.list(sheet)) {
            if (!selected.contains(p.id())) continue;
            Figures before = rollup.figures(sheet);
            people.retire(p.id(), from);
            Person now = people.find(sheet, p.id());
            audit.record(AuditLine.of("PERSON_RETIRED", sheet, user, "name=" + now.name(),
                    "from=" + now.retiredFrom()));
            rollup.record(sheet, user, before);
            retired++;
        }
        return new BulkRetireResponse(retired);
    }
}
