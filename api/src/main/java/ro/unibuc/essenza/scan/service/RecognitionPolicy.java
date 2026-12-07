package ro.unibuc.essenza.scan.service;

import org.springframework.stereotype.Component;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.scan.domain.ScanStatus;

/** Thresholds from the design report, 3.2: s1 = best perfume score, s2 = runner-up score. */
@Component
public class RecognitionPolicy {

    private final EssenzaProperties.Scan parameters;

    public RecognitionPolicy(EssenzaProperties properties) {
        this.parameters = properties.scan();
    }

    // Absorbs float rounding at the bounds, e.g. 0.85 - 0.80 = 0.04999... must still pass delta = 0.05.
    private static final double EPSILON = 1e-9;

    public ScanStatus decide(double s1, double s2) {
        if (s1 >= parameters.tauHigh() - EPSILON && s1 - s2 >= parameters.delta() - EPSILON) {
            return ScanStatus.MATCHED;
        }
        if (s1 >= parameters.tauLow() - EPSILON) {
            return ScanStatus.AMBIGUOUS;
        }
        return ScanStatus.NOT_FOUND;
    }
}
