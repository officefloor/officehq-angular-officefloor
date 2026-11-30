package net.officefloor.hq.app.sheet;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateSheetLoad {
    public void validate(@RequestBody @Valid SheetLoadRequest request, Out<SheetLoadRequest> body) {
        body.set(request);
    }
}
