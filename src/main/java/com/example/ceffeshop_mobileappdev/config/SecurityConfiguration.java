package com.example.ceffeshop_mobileappdev.config;

import static org.springframework.security.config.Customizer.withDefaults;

import com.example.ceffeshop_mobileappdev.security.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;
import tech.jhipster.config.JHipsterProperties;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Configuration
@EnableMethodSecurity(securedEnabled = true)
public class SecurityConfiguration {

    private final JHipsterProperties jHipsterProperties;

    public SecurityConfiguration(JHipsterProperties jHipsterProperties) {
        this.jHipsterProperties = jHipsterProperties;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Converts the space-delimited "auth" claim (see AuthenticateController#createToken)
     * into Spring Security GrantedAuthority list. Without this, JWT authentication succeeds
     * but the resulting Authentication always has an empty authorities collection, so every
     * hasAuthority()/hasAnyAuthority() check (including @PreAuthorize) silently fails for
     * every role.
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        Converter<Jwt, Collection<GrantedAuthority>> authoritiesConverter = jwt -> {
            String authClaim = jwt.getClaimAsString(SecurityUtils.AUTHORITIES_CLAIM);
            if (authClaim == null || authClaim.isBlank()) {
                return List.of();
            }
            return Arrays.stream(authClaim.split(" "))
                .filter(a -> !a.isBlank())
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toList());
        };
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
        return converter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(withDefaults())
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(authz ->
                // prettier-ignore
                authz
                    .requestMatchers("/v3/api-docs/**").permitAll()
                    .requestMatchers("/swagger-ui/**").permitAll()
                    .requestMatchers("/swagger-ui.html").permitAll()

                    .requestMatchers(HttpMethod.POST, "/api/authenticate").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/authenticate").permitAll()
                    .requestMatchers("/api/register").permitAll()
                    .requestMatchers("/api/activate").permitAll()
                    .requestMatchers("/api/account/reset-password/init").permitAll()
                    .requestMatchers("/api/account/reset-password/finish").permitAll()
                    .requestMatchers("/api/admin/**").hasAuthority(AuthoritiesConstants.ADMIN)

                    .requestMatchers(HttpMethod.GET, "/api/categories/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/menu-items/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/customization-groups/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/customization-options/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/branches/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/branches/open").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/menu-items/by-branch/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/menu-items/*/detail").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/coupons/validate").permitAll()
                    .requestMatchers("/api/payment/**").permitAll()
                    .requestMatchers("/ws/**").permitAll()

                    .requestMatchers("/uploads/**").permitAll()

                    .requestMatchers("/api/mobile/**").authenticated()
                    .requestMatchers("/api/loyalty/**").authenticated()
                    .requestMatchers("/api/**").authenticated()
                    .requestMatchers("/websocket/**").authenticated()
//                    .requestMatchers("/v3/api-docs/**").hasAuthority(AuthoritiesConstants.ADMIN)
                    .requestMatchers("/management/health").permitAll()
                    .requestMatchers("/management/health/**").permitAll()
                    .requestMatchers("/management/info").permitAll()
                    .requestMatchers("/management/prometheus").permitAll()
                    .requestMatchers("/management/**").hasAuthority(AuthoritiesConstants.ADMIN)
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(exceptions ->
                exceptions
                    .authenticationEntryPoint(new BearerTokenAuthenticationEntryPoint())
                    .accessDeniedHandler(new BearerTokenAccessDeniedHandler())
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }
}
