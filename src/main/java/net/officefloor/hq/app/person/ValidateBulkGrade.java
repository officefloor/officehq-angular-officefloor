package net.officefloor.hq.app.person;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a bulk grade by the person form's rules: a grade, a from-date blank or a date, and people selected. */
public class ValidateBulkGrade {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkGradeRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<BulkGradeChange> out) throws InvalidPersonException {
        if (settings.isViewer(sheetId, request == null ? null : request.user())) {
            throw new InvalidPersonException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidPersonException(SettingsRepository.ARCHIVED_REFUSED);
        }
        // the person form's rules, with a stand-in name (a bulk grade keeps each person's name)
        PersonChange rules = PersonRules.check(sheetId, request == null ? null
                : new PersonRequest(request.user(), "-", request.grade(), request.gradeFrom(), null, null), sheets);
        Set<Long> ids = new LinkedHashSet<>();
        for (String raw : request.personIds() == null ? java.util.List.<String>of() : request.personIds()) {
            try {
                ids.add(Long.parseLong(raw == null ? "" : raw.trim()));
            } catch (NumberFormatException e) {
                throw new InvalidPersonException("No such person: " + raw);
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select the people to grade first");
        }
        out.set(new BulkGradeChange(rules.sheetId(), rules.user(), ids, rules.grade(), rules.gradeFrom()));
    }
}
