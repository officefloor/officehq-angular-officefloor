package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.asof.AsOfView;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

public class LoadCrews {
    public void load(@PathVariable("sheetId") String sheetId, CrewRepository crews,
            @RequestParam(name = AsOfView.PARAM, required = false) String asOf, @RequestParam(name = AsOfView.PREVIEW, required = false) String preview, AsOfView view,
            Out<CrewsResponse> out) {
        String id = sheetId.trim();
        out.set(view.read(id, asOf, preview, () -> new CrewsResponse(crews.list(id))));
    }
}
