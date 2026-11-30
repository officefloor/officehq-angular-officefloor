package net.officefloor.hq.app.pool;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidatePool {
    static final int NAME_MAX = 200;

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid PoolRequest request, Out<ValidPool> body)
            throws InvalidPoolException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPoolException("Give the pool a name.");
        }
        if (name.length() > NAME_MAX) {
            throw new InvalidPoolException("The pool's name is too long.");
        }
        body.set(new ValidPool(request.user().trim(), name));
    }
}
