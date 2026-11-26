package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Stores the validated setting on the sheet (a dated one from its from-date, else the sheet's today) (creating the sheet when never loaded), audits the rollups it moved
 *  (a floor moves live dues), and publishes the sheet. */
public class ApplySetting {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidSetting setting,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidSettingException {
        String id = SheetIds.valid(sheetId);
        if (ValidateSetting.PARENT.equals(setting.key()) && !setting.parent().isEmpty()) {
            String parent = setting.parent();
            if (parent.equals(id)) {
                throw new InvalidSettingException("A sheet cannot be its own parent");
            }
            if (repository.today(parent) == null) {
                throw new InvalidSettingException("The parent sheet does not exist (it has never been loaded)");
            }
            if (repository.ancestors(parent).contains(id)) {
                throw new InvalidSettingException("The parent sheet has this sheet as an ancestor");
            }
        }
        repository.ensure(id);
        Sheet before = repository.find(id);
        if (ValidateSetting.PERIOD_NUMBERING_FROM.equals(setting.key())) {
            repository.setPeriodNumberingFrom(id, setting.date());
        } else if (Permissions.actionOf(setting.key()) != null) {
            repository.setPermission(id, Permissions.actionOf(setting.key()), setting.roles());
        } else if (ValidateSetting.GRACE_DAYS.equals(setting.key())) {
            repository.setGraceDays(id, setting.value() == null ? null : setting.value().intValue());
        } else if (ValidateSetting.ESCALATE_AFTER.equals(setting.key())) {
            repository.setEscalateAfter(id, setting.value() == null ? null : setting.value().intValue());
        } else if (ValidateSetting.SCORE_MID.equals(setting.key())) {
            repository.setScoreMid(id, setting.value() == null ? null : setting.value().intValue());
        } else if (ValidateSetting.SCORE_HIGH.equals(setting.key())) {
            repository.setScoreHigh(id, setting.value() == null ? null : setting.value().intValue());
        } else if (ValidateSetting.SCORE_LOG.equals(setting.key())) {
            repository.setScoreLog(id, !setting.parent().isEmpty());
        } else if (ValidateSetting.REVIEW_SLA.equals(setting.key())) {
            repository.setReviewSla(id, setting.value() == null ? null : setting.value().intValue());
        } else if (ValidateSetting.PENDING_SLA.equals(setting.key())) {
            repository.setPendingSla(id, setting.value() == null ? null : setting.value().intValue());
        } else if (ValidateSetting.MAX_OPEN.equals(setting.key())) {
            repository.setMaxOpen(id, setting.value() == null ? null : setting.value().intValue());
        } else if (ValidateSetting.PARENT.equals(setting.key())) {
            repository.setParent(id, setting.parent().isEmpty() ? null : setting.parent());
        } else if (ValidateSetting.DEFAULT_GRADE.equals(setting.key())) {
            repository.setDefaultGrade(id, setting.parent().isEmpty() ? null : setting.parent());
        } else if (ValidateSetting.PROOF_KINDS.equals(setting.key())) {
            repository.setProofKinds(id, setting.parent().isEmpty() ? null : setting.parent());
        } else if (ValidateSetting.FISCAL_START_MONTH.equals(setting.key())) {
            repository.setFiscalStartMonth(id, setting.value().intValue());
        } else if (ValidateSetting.POT.equals(setting.key())) {
            repository.setPot(id, setting.value());
        } else if (ValidateSetting.ALERT_THRESHOLD.equals(setting.key())) {
            repository.setAlertThreshold(id, setting.value());
        } else if (ValidateSetting.ENTRY_DATE.equals(setting.key())) {
            repository.setEntryDate(id, setting.date());
        } else if (ValidateSetting.POLICY_DATE.equals(setting.key())) {
            repository.setPolicyDate(id, setting.date());
        } else {
            // a dated setting: recorded from its from-date (the sheet's today when none was given)
            LocalDate from = setting.from() != null ? setting.from() : repository.today(id);
            repository.setSetting(id, setting.key(), from, setting.value());
        }
        audit.settingChanged(id, user, setting.key(), setting.text(), setting.from());
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
