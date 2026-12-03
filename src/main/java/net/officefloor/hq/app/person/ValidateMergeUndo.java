package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateMergeUndo {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid MergeUndoRequest request, Out<MergeUndoRequest> body)
            throws ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        body.set(new MergeUndoRequest(request.user().trim()));
    }
}
