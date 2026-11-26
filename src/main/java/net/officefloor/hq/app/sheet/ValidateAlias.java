package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates an alias: required (stored trimmed), at most 200 characters. */
public class ValidateAlias {
    public void validate(@RequestBody AliasRequest request, Out<ValidAlias> alias) throws InvalidPersonException {
        String a = request == null || request.alias() == null ? "" : request.alias().trim();
        if (a.isEmpty()) {
            throw new InvalidPersonException("Enter an alias");
        }
        if (a.length() > 200) {
            throw new InvalidPersonException("An alias must be at most 200 characters");
        }
        alias.set(new ValidAlias(a));
    }
}
