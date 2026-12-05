package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's proof kinds (blank: none). */
public class SaveProofKinds {
    public void save(@Val ProofKinds kinds, @Val Sheet sheet, SettingsRepository repository) {
        repository.setProofKinds(sheet.id(), kinds.kinds());
    }
}
