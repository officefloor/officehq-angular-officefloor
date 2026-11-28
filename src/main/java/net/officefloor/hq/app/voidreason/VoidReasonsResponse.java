package net.officefloor.hq.app.voidreason;

import java.util.List;

/** The sheet's void reasons, in the order added. */
public record VoidReasonsResponse(List<String> reasons) {
}
