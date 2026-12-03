package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate that an alias is given (not blank) before anything is written. */
public class ValidateAlias {
    public void validate(@RequestBody(required = false) AliasRequest request, Out<AliasFields> fields)
            throws InvalidSheetRequestException {
        String alias = request == null || request.alias() == null ? "" : request.alias().trim();
        if (alias.isEmpty()) {
            throw new InvalidSheetRequestException("Enter an alias.");
        }
        if (alias.length() > 200) {
            throw new InvalidSheetRequestException("An alias is at most 200 characters.");
        }
        fields.set(new AliasFields(alias));
    }
}
