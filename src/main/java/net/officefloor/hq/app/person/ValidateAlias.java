package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks an alias to add before anything is written: a loaded sheet, a signed-in user and an alias that is not blank. */
public class ValidateAlias {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody AliasRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            PersonRepository repository, Out<ValidAlias> body) throws InvalidPersonException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidPersonException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String alias = request == null || request.alias() == null ? "" : request.alias().strip();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        if (alias.isBlank()) {
            throw new InvalidPersonException("Enter an alias.");
        }
        if (alias.length() > 200) {
            throw new InvalidPersonException("An alias can be at most 200 characters.");
        }
        body.set(new ValidAlias(id, by, alias));
    }
}
