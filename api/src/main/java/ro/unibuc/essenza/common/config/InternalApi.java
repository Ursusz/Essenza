package ro.unibuc.essenza.common.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks controllers of the internal interface (e.g. the scan-processor callback): they don't get
 * the /api/v1 prefix, live under /internal and require the shared secret. nginx doesn't expose them.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface InternalApi {
}
