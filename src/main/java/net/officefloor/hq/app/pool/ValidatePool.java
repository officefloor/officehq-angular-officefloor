package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a pool for a sheet that exists: a name, trimmed, not blank and not already on the sheet. */
public class ValidatePool {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PoolRequest request, SettingsRepository settings,
            SheetRepository sheets, PoolRepository pools, Out<PoolChange> out) throws InvalidPoolException {
        String id = PoolRules.sheet(sheetId, request == null ? null : request.user(), settings, sheets);
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPoolException("A pool needs a name");
        }
        if (name.length() > 200) {
            throw new InvalidPoolException("A pool name is at most 200 characters");
        }
        if (pools.exists(id, name)) {
            throw new InvalidPoolException("There is already a pool " + name);
        }
        if (pools.crewExists(id, name)) {
            throw new InvalidPoolException("There is already a crew " + name);
        }
        out.set(new PoolChange(id, request.user().trim(), name));
    }
}
