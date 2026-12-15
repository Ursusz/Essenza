package ro.unibuc.essenza.scan.service;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.repository.ScanRepository;

/** Who may act on a scan: anyone who knows the id of an anonymous scan, only the owner of a member's scan. */
@Component
class ScanAccess {

    private final ScanRepository scanRepository;
    private final CurrentUser currentUser;

    ScanAccess(ScanRepository scanRepository, CurrentUser currentUser) {
        this.scanRepository = scanRepository;
        this.currentUser = currentUser;
    }

    Scan find(UUID scanId) {
        return scanRepository.findById(scanId).orElseThrow(() -> new NotFoundException("Scanarea", scanId));
    }

    Scan findOwned(UUID scanId) {
        Scan scan = find(scanId);
        if (scan.getUserId() != null && currentUser.id().filter(scan.getUserId()::equals).isEmpty()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "SCAN_NOT_OWNED", "Scanarea aparține altui utilizator.");
        }
        return scan;
    }

    static ApiException invalidState(Scan scan) {
        return new ApiException(HttpStatus.CONFLICT, "INVALID_SCAN_STATE",
                "Operația nu este permisă în starea " + scan.getStatus() + ".");
    }
}
