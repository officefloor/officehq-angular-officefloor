package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Delegates the steward role to the user for the from-date (blank: the sheet's today) to the to-date (blank: the
 * from-date), inclusive; refused unless the signed-in user is a steward of the sheet by their own role (a delegated
 * steward may not delegate), or when the to-date is before the from-date. Publishes the sheet.
 */
public class ApplyDelegation {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void apply(@PathVariable("sheetId") String sheetId, @Val DelegationRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidDelegationException {
        String id = SheetIds.valid(sheetId);
        String by = user == null ? "" : user.trim();
        repository.ensure(id);
        repository.lockSheet(id);
        if (!"steward".equals(repository.storedRole(id, by))) {
            throw new InvalidDelegationException("Only a steward can delegate the steward role");
        }
        LocalDate from = date(request.from(), repository.today(id), "Enter a from-date as yyyy-mm-dd");
        LocalDate to = date(request.to(), from, "Enter a to-date as yyyy-mm-dd");
        if (to.isBefore(from)) {
            throw new InvalidDelegationException("The to-date must not be before the from-date");
        }
        repository.addDelegation(id, request.user(), by, from, to);
        audit.delegated(id, by, request.user(), from, to);
        sheet.set(repository.find(id));
    }

    private static LocalDate date(String text, LocalDate blank, String message) throws InvalidDelegationException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return blank;
        }
        try {
            return LocalDate.parse(t, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidDelegationException(message);
        }
    }
}
