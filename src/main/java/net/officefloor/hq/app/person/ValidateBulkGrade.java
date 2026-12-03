package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a bulk grade before anything is written: a grade, a valid from-date and at least one person. As a bulk
 * open counts the claims it may not open, a viewer's bulk grade changes no one: it answers 0 changed and writes
 * nothing. An archived sheet refuses it.
 */
public class ValidateBulkGrade {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, net.officefloor.hq.app.grade.GradeRepository grades,
            @RequestBody @Valid BulkGradeRequest request, Out<BulkGradeRequest> body)
            throws InvalidPersonException, ViewerRefusedException {
        if (viewerSettings.archived(sheetId == null ? "" : sheetId.trim())) {
            Viewers.refuse(viewerSettings, sheetId, request.user());
        }
        boolean viewer = SettingsRepository.VIEWER.equals(viewerSettings.roleOf(sheetId == null ? "" : sheetId.trim(),
                request.user() == null ? "" : request.user().trim()));
        if (request.grade() == null || !grades.grades(sheetId).contains(request.grade())) {
            throw new InvalidPersonException("The grade must be one of the sheet's grades.");
        }
        String from = request.from() == null || request.from().isBlank() ? null : request.from().trim();
        if (from != null) {
            try {
                from = LocalDate.parse(from).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The grade's from-date must be a date (yyyy-mm-dd).");
            }
        }
        List<Long> ids = request.personIds() == null ? List.of()
                : new ArrayList<>(new LinkedHashSet<>(request.personIds().stream().filter(java.util.Objects::nonNull).toList()));
        if (ids.isEmpty()) {
            throw new InvalidPersonException("Select at least one person to grade.");
        }
        body.set(new BulkGradeRequest(request.user().trim(), request.grade(), from, viewer ? List.of() : ids));
    }
}
