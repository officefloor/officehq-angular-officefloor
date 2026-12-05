package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the alias from the body, trimmed; refuses a blank one. */
public class ValidateAlias {
    public void validate(@RequestBody(required = false) AliasRequest request, Out<ValidAlias> body)
            throws InvalidPersonException {
        String alias = request == null || request.alias() == null ? "" : request.alias().trim();
        if (alias.isEmpty()) {
            throw new InvalidPersonException("Enter an alias.");
        }
        body.set(new ValidAlias(alias));
    }
}
