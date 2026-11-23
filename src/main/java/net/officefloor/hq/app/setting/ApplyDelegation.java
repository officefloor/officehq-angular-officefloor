package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Record the delegation. Only a user assigned the steward role delegates (a delegated user does
 *  not pass it on), and the to-date may not be before the from-date. */
public class ApplyDelegation {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void apply(@Val DelegationInput input, @Val Sheet sheet, SheetRoleRepository roles,
            DelegationRepository delegations, HttpServletRequest http, Out<Delegation> delegationOut)
            throws InvalidSettingException {
        String by = Audit.user(http);
        if (!SheetRole.STEWARD.equals(roles.assignedRoleOf(sheet.getId(), by))) {
            throw new InvalidSettingException("Only a steward can delegate the steward role.");
        }
        LocalDate from = input.from().isEmpty() ? sheet.getToday() : date(input.from(), "from-date");
        LocalDate to = input.to().isEmpty() ? from : date(input.to(), "to-date");
        if (to.isBefore(from)) {
            throw new InvalidSettingException("The to-date must be on or after the from-date.");
        }
        delegationOut.set(delegations.save(new Delegation(sheet.getId(), by, input.user(), from, to)));
    }

    private static LocalDate date(String text, String what) throws InvalidSettingException {
        try {
            return LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("The " + what + " must be a real date (yyyy-mm-dd).");
        }
    }
}
