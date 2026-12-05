package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the pool; refuses (writing nothing) a name the sheet already has. The pool name goes on. */
public class SavePool {
    public ValidPool save(@Val ValidPool request, @Val Sheet sheet, PoolRepository repository)
            throws InvalidPoolException {
        if (!repository.add(sheet.id(), request.name())) {
            throw new InvalidPoolException("\"" + request.name() + "\" is already a pool or a crew on the sheet.");
        }
        return request;
    }
}
