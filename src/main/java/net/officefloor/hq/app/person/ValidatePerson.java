package net.officefloor.hq.app.person;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidatePerson {
    private static final java.util.regex.Pattern TERMS = java.util.regex.Pattern.compile("\\d{1,4}");

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, net.officefloor.hq.app.grade.GradeRepository grades, @RequestBody @Valid PersonRequest request, Out<PersonRequest> body)
            throws InvalidPersonException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        body.set(check(request, grades.grades(sheetId)));
    }

    /** The person form's rules for one person: refuses an invalid one, else gives it trimmed and normalised. */
    static PersonRequest check(PersonRequest request, java.util.Collection<String> grades) throws InvalidPersonException {
        if (request.name() == null || request.name().trim().isEmpty()) {
            throw new InvalidPersonException("A person needs a name.");
        }
        if (request.grade() == null || !grades.contains(request.grade())) {
            throw new InvalidPersonException("The grade must be one of the sheet's grades.");
        }
        String from = request.gradeFrom() == null || request.gradeFrom().isBlank() ? null : request.gradeFrom().trim();
        if (from != null) {
            try {
                from = LocalDate.parse(from).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The grade's from-date must be a date (yyyy-mm-dd).");
            }
        }
        String terms = request.terms() == null || request.terms().isBlank() ? null : request.terms().trim();
        if (terms != null) {
            if (!TERMS.matcher(terms).matches()) {
                throw new InvalidPersonException("The terms must be a whole number of days from 0 to 9999, or blank for none.");
            }
            terms = String.valueOf(Integer.parseInt(terms));
        }
        String termsFrom = request.termsFrom() == null || request.termsFrom().isBlank() ? null : request.termsFrom().trim();
        if (termsFrom != null) {
            try {
                termsFrom = LocalDate.parse(termsFrom).toString();
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The terms' from-date must be a date (yyyy-mm-dd).");
            }
        }
        String contact = request.contact() == null || request.contact().isBlank() ? null
                : request.contact().trim().toLowerCase(java.util.Locale.ROOT);
        String tags;
        try {
            tags = net.officefloor.hq.app.claim.ClaimTags.tags(request.tags());
        } catch (net.officefloor.hq.app.claim.InvalidClaimException e) {
            throw new InvalidPersonException(e.getMessage());
        }
        return new PersonRequest(request.user(), request.name().trim(), request.grade(), request.version(), from, terms,
                contact, tags, termsFrom);
    }
}
