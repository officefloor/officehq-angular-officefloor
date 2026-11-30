package net.officefloor.hq.app.claim;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

/** Body of a bulk settle: the signed-in user and the selected claims' ids, in list order. */
public record BulkSettleRequest(@NotBlank String user, List<Long> claimIds) {
}
