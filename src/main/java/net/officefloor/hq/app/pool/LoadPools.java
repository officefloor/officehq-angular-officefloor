package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.asof.AsOfView;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

public class LoadPools {
    public void load(@PathVariable("sheetId") String sheetId, PoolRepository pools,
            @RequestParam(name = AsOfView.PARAM, required = false) String asOf, @RequestParam(name = AsOfView.PREVIEW, required = false) String preview, AsOfView view,
            Out<PoolsResponse> out) {
        String id = sheetId.trim();
        out.set(view.read(id, asOf, preview, () -> new PoolsResponse(pools.list(id))));
    }
}
