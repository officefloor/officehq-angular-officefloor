package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a statement before anything is written: a loaded sheet, a signed-in user and, when it is
 * taken as of a date, a date (yyyy-mm-dd) on or before the sheet's today.
 */
public class ValidateStatement {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody StatementRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            PersonRepository repository, Out<ValidStatement> body) throws InvalidPersonException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidPersonException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        String asOfText = request == null || request.asOf() == null ? "" : request.asOf().trim();
        java.time.LocalDate asOf = null;
        if (!asOfText.isEmpty()) {
            try {
                asOf = java.time.LocalDate.parse(asOfText);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidPersonException("Enter the statement date as yyyy-mm-dd.");
            }
            if (asOf.isAfter(repository.today(id))) {
                throw new InvalidPersonException("A statement cannot be taken as of a date after the sheet's today.");
            }
        }
        body.set(new ValidStatement(id, by, asOf));
    }
}
