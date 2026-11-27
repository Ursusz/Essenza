package ro.unibuc.essenza.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Adds /api/v1 to every controller, so modules only declare their own path,
 * e.g. {@code @RequestMapping("/scans")} is served at {@code /api/v1/scans}.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(ApiPaths.PUBLIC_V1,
                HandlerTypePredicate.forBasePackage("ro.unibuc.essenza")
                        .and(type -> !type.isAnnotationPresent(InternalApi.class)));
    }
}
