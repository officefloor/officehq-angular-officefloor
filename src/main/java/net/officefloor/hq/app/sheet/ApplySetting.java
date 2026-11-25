package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Stores the validated setting on the sheet (creating the sheet when never loaded), audits the rollups it moved
 *  (a floor moves live dues), and publishes the sheet. */
public class ApplySetting {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidSetting setting,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        Sheet before = repository.find(id);
        if (ValidateSetting.PERIOD_NUMBERING_FROM.equals(setting.key())) {
            repository.setPeriodNumberingFrom(id, setting.date());
        } else if (ValidateSetting.POLICY_DATE.equals(setting.key())) {
            repository.setPolicyDate(id, setting.date());
        } else if (ValidateSetting.CAP.equals(setting.key())) {
            repository.setCap(id, setting.value());
        } else if (ValidateSetting.FLOOR.equals(setting.key())) {
            repository.setFloor(id, setting.value());
        } else if (ValidateSetting.LATE_PCT.equals(setting.key())) {
            repository.setLatePct(id, setting.value());
        } else if (GradeTerms.gradeOf(setting.key()) != null) {
            repository.setGradeTerms(id, GradeTerms.gradeOf(setting.key()),
                    setting.value() == null ? null : setting.value().intValueExact());
        } else if (ValidateSetting.TERMS.equals(setting.key())) {
            repository.setTerms(id, setting.value().intValueExact());
        } else {
            repository.setClerkLimit(id, setting.value());
        }
        audit.settingChanged(id, user, setting.key(), setting.text());
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
