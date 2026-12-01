package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimLine {
    static final int LABEL_MAX = 500;

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid ClaimLineRequest request, Out<ClaimLine> body)
            throws ViewerRefusedException, InvalidClaimException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String label = request.label() == null ? "" : request.label().trim();
        if (label.isEmpty()) {
            throw new InvalidClaimException("A line needs a label.");
        }
        if (label.length() > LABEL_MAX) {
            throw new InvalidClaimException("The label is too long.");
        }
        String qtyText = request.qty() == null ? "" : request.qty().trim();
        if (!qtyText.matches("\\d{1,9}") || Integer.parseInt(qtyText) < 1) {
            throw new InvalidClaimException("The quantity must be a whole number of 1 or more.");
        }
        String unitText = request.unit() == null ? "" : request.unit().trim();
        if (!unitText.matches("\\d{1,13}(\\.\\d{1,2})?")) {
            throw new InvalidClaimException("The unit amount must be a number of 0.00 or more with up to two decimals.");
        }
        body.set(new ClaimLine(request.user().trim(), label, Integer.parseInt(qtyText),
                new BigDecimal(unitText).setScale(2)));
    }
}
