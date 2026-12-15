package ro.unibuc.essenza.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import ro.unibuc.essenza.auth.repository.AppUserRepository;
import ro.unibuc.essenza.auth.service.JwtAuthenticationFilter;
import ro.unibuc.essenza.auth.service.JwtService;

@Configuration
public class SecurityConfig {

    private static final String V1 = ApiPaths.PUBLIC_V1;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, EssenzaProperties properties,
                                                   JwtService jwtService, AppUserRepository users)
            throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new InternalSecretFilter(properties.security().internalSecret()),
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, users),
                        UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(ApiPaths.INTERNAL + "/**").hasRole(InternalSecretFilter.ROLE)
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(V1 + "/admin/**").hasRole("ADMIN")
                        .requestMatchers(V1 + "/auth/me", V1 + "/me/**", V1 + "/quests", V1 + "/wardrobe/**",
                                V1 + "/perfume-requests/**", V1 + "/notifications/**").authenticated()
                        .requestMatchers(HttpMethod.POST, V1 + "/perfumes/*/reviews", V1 + "/reviews/*/report",
                                V1 + "/articles", V1 + "/articles/*/report").authenticated()
                        .requestMatchers(V1 + "/users", V1 + "/users/**", V1 + "/perfumes/*/match").authenticated()
                        .requestMatchers(HttpMethod.POST, V1 + "/guess", V1 + "/reviews/*/helpful").authenticated()
                        .requestMatchers(HttpMethod.DELETE, V1 + "/reviews/*/helpful").authenticated()
                        .requestMatchers(HttpMethod.PUT, V1 + "/articles/*").authenticated()
                        .requestMatchers(HttpMethod.DELETE, V1 + "/articles/*").authenticated()
                        // Visitors can scan, search and read (design report, 2); member-only actions
                        // inside public paths are checked by the services.
                        .requestMatchers(V1 + "/**").permitAll()
                        .anyRequest().denyAll())
                .exceptionHandling(e -> e.authenticationEntryPoint(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        return http.build();
    }
}
