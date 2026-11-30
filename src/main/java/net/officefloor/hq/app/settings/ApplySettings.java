package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Save the settings being changed; a new floor moves the live dues, so the figures that moved are recorded. */
public class ApplySettings {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidSettings request, SheetRepository sheets,
            SettingsRepository settings, Audit audit, Rollup rollup, Out<SettingsResponse> out)
            throws SheetNotFoundException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        Rollup.Snapshot before = rollup.take(id);
        if (request.clerkLimitChanged()) {
            settings.setClerkLimit(id, request.clerkLimit());
            audit.change("SETTING_CHANGED", id, request.user(), "key=clerk-limit",
                    "value=" + (request.clerkLimit() == null ? "" : request.clerkLimit().toPlainString()));
        }
        if (request.floor() != null) {
            settings.setFloor(id, request.floor());
            audit.change("SETTING_CHANGED", id, request.user(), "key=floor",
                    "value=" + request.floor().toPlainString());
        }
        if (request.terms() != null) {
            settings.setTerms(id, request.terms());
            audit.change("SETTING_CHANGED", id, request.user(), "key=terms", "value=" + request.terms());
        }
        for (java.util.Map.Entry<String, java.util.Optional<Integer>> e : request.gradeTerms().entrySet()) {
            settings.setGradeTerms(id, e.getKey(), e.getValue().orElse(null));
            audit.change("SETTING_CHANGED", id, request.user(), "key=terms-" + e.getKey(),
                    "value=" + e.getValue().map(String::valueOf).orElse(""));
        }
        if (request.latePct() != null) {
            settings.setLatePct(id, request.latePct());
            audit.change("SETTING_CHANGED", id, request.user(), "key=late-pct",
                    "value=" + request.latePct().toPlainString());
        }
        if (request.policyDateChanged()) {
            settings.setPolicyDate(id, request.policyDate());
            audit.change("SETTING_CHANGED", id, request.user(), "key=policy-date",
                    "value=" + (request.policyDate() == null ? "" : request.policyDate().toString()));
        }
        if (request.periodNumberingFromChanged()) {
            settings.setPeriodNumberingFrom(id, request.periodNumberingFrom());
            audit.change("SETTING_CHANGED", id, request.user(), "key=period-numbering-from",
                    "value=" + (request.periodNumberingFrom() == null ? "" : request.periodNumberingFrom().toString()));
        }
        if (request.capChanged()) {
            settings.setCap(id, request.cap());
            audit.change("SETTING_CHANGED", id, request.user(), "key=cap",
                    "value=" + (request.cap() == null ? "" : request.cap().toPlainString()));
        }
        rollup.record(id, request.user(), before);
        out.set(settings.settings(id));
    }
}
