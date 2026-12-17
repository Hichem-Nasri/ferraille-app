package tn.ferraille.vin;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tn.ferraille.common.ApiException;

/**
 * Lecture d'un numéro VIN pour remplir une demande de pièce.
 */
@RestController
public class VinController {

    private final VinService service;

    public VinController(VinService service) {
        this.service = service;
    }

    @GetMapping("/api/vin/{vin}")
    public VinService.VinInfo lookup(@PathVariable String vin) {
        VinService.VinInfo info = service.lookup(vin);
        if (info == null) {
            throw ApiException.badRequest("Numéro VIN invalide : il doit faire 17 caractères (sans I, O ni Q).");
        }
        return info;
    }
}
