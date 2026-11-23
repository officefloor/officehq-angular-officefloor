package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Record each setting saved in the audit file (once the change is written): the clerk limit
 *  (blank when no limit), then the floor, then the terms, then the late percent, then the policy date (blank when none), then
 *  the period numbering, then each grade's own terms (blank when none). */
public class AuditSettingChanged {

    public void audit(@Val SettingsInput input, @Val Sheet sheet, SheetRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        String user = Audit.user(http);
        if (input.clerkLimitGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=clerk-limit",
                    "value=" + (input.clerkLimit() == null ? "" : input.clerkLimit().toPlainString()));
        }
        if (input.floor() != null) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=floor",
                    "value=" + input.floor().toPlainString());
        }
        if (input.terms() != null) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=terms", "value=" + input.terms());
        }
        if (input.latePct() != null) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=late-pct",
                    "value=" + input.latePct().toPlainString());
        }
        if (input.policyDateGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=policy-date",
                    "value=" + (input.policyDate() == null ? "" : input.policyDate().toString()));
        }
        if (input.periodNumberingFromGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=period-numbering-from",
                    "value=" + (input.periodNumberingFrom() == null ? "" : input.periodNumberingFrom().toString()));
        }
        input.gradeTerms().forEach((grade, days) -> audit.change("SETTING_CHANGED", sheet.getId(), user,
                "key=terms-" + grade, "value=" + days.map(String::valueOf).orElse("")));
        if (input.capGiven()) {
            audit.change("SETTING_CHANGED", sheet.getId(), user, "key=cap",
                    "value=" + (input.cap() == null ? "" : input.cap().toPlainString()));
        }
    }
}
