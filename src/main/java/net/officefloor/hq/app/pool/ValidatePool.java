package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a pool before anything is written: a signed-in user, a loaded sheet, a name that
 * is not blank (surrounding spaces removed) and not already a pool on the sheet. Publishes the checked pool.
 */
public class ValidatePool {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PoolRequest request,
            SettingRepository settings, PoolRepository repository, Out<ValidPool> pool) throws InvalidPoolException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPoolException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPoolException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidPoolException::new);
        if (name.isEmpty()) {
            throw new InvalidPoolException("Enter a pool name.");
        }
        if (name.length() > 200) {
            throw new InvalidPoolException("Keep the pool name to 200 characters.");
        }
        if (repository.exists(id, name)) {
            throw new InvalidPoolException("There is already a pool with that name.");
        }
        if (repository.crewExists(id, name)) {
            throw new InvalidPoolException("There is already a crew with that name.");
        }
        pool.set(new ValidPool(by, id, name));
    }
}
