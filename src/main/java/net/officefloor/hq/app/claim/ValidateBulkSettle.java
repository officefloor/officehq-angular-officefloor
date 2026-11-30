package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a bulk settle before anything is written: a viewer is refused, and at least one claim is selected. */
public class ValidateBulkSettle {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid BulkSettleRequest request, Out<BulkSettleRequest> body)
            throws InvalidClaimException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        List<Long> ids = request.claimIds() == null ? List.of()
                : new ArrayList<>(new LinkedHashSet<>(request.claimIds().stream().filter(java.util.Objects::nonNull).toList()));
        if (ids.isEmpty()) {
            throw new InvalidClaimException("Select at least one claim to settle.");
        }
        body.set(new BulkSettleRequest(request.user().trim(), ids));
    }
}
