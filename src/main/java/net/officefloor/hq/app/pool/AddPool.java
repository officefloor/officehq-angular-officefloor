package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Add a pool to the sheet (name trimmed, not blank, unique on the sheet, and not the name of a crew: a crew is also a pool). A refusal writes nothing. */
public class AddPool {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PoolRequest request,
            SheetRepository sheets, SettingRepository settings, PoolRepository pools, Audit audit,
            ObjectResponse<List<PoolResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) throw new InvalidSheetException("Enter a pool name.");
        if (name.length() > 200) throw new InvalidSheetException("The pool name is too long.");
        if (pools.has(id, name)) throw new InvalidSheetException("There is already a pool named " + name + ".");
        if (pools.hasCrew(id, name))
            throw new InvalidSheetException("There is already a crew named " + name + ": a crew is also a pool.");
        pools.add(id, name);
        audit.record("POOL_ADDED sheet=" + id + " by=" + by + " name=" + name);
        response.send(pools.list(id));
    }
}
