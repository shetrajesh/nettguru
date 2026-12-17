
package com.nettguru.springapp.config;

import java.util.List;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.nettguru.springapp.service.AdminUserDetailsService;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(
            AdminUserDetailsService adminUserDetailsService,
            PasswordEncoder passwordEncoder) {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(adminUserDetailsService);

        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration) throws Exception {

        return configuration.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(
                List.of("http://localhost:4200"));

        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    // Prevent automatic servlet-container registration.
    // The filter will run only inside the Spring Security chain.
    @Bean
    public FilterRegistrationBean<SecurityVersionFilter>
            securityVersionFilterRegistration(
                    SecurityVersionFilter securityVersionFilter) {

        FilterRegistrationBean<SecurityVersionFilter> registration =
                new FilterRegistrationBean<>();

        registration.setFilter(securityVersionFilter);
        registration.setEnabled(false);

        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            DaoAuthenticationProvider authenticationProvider,
            SecurityVersionFilter securityVersionFilter)
            throws Exception {

        http
            .cors(cors -> cors
                .configurationSource(corsConfigurationSource()))

            .csrf(csrf -> csrf
                .csrfTokenRepository(
                    CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(
                    new CsrfTokenRequestAttributeHandler())
            )

            .authenticationProvider(authenticationProvider)

            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
            )

            .addFilterBefore(
                securityVersionFilter,
                AnonymousAuthenticationFilter.class
            )

            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/auth/csrf"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/login",
                    "/api/auth/verify-otp",
                    "/api/auth/resend-otp"
                ).permitAll()

                // Password reset endpoints
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/forgot-password",
                    "/api/auth/resend-reset-otp",
                    "/api/auth/verify-reset-otp",
                    "/api/auth/reset-password"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/invitations/validate"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/invitations/register",
                    "/api/invitations/accept"
                ).permitAll()

                .requestMatchers(
                    "/api/client/documents",
                    "/api/client/documents/**"
                ).hasRole("CLIENT")

                .requestMatchers(
                    "/api/associate/requests",
                    "/api/associate/requests/**"
                ).hasRole("ASSOCIATE")

                .requestMatchers(
                    "/api/associate/questions",
                    "/api/associate/questions/**"
                ).hasRole("ASSOCIATE")

                .requestMatchers(
                    "/api/client/requests",
                    "/api/client/requests/**"
                ).hasRole("CLIENT")

                .requestMatchers(
                    "/api/client/questions",
                    "/api/client/questions/**"
                ).hasRole("CLIENT")

                .requestMatchers(
                    "/api/associate/reports",
                    "/api/associate/reports/**"
                ).hasRole("ASSOCIATE")

                .requestMatchers(
                    "/api/reviewer/reports",
                    "/api/reviewer/reports/**"
                ).hasRole("REVIEWER")

                .requestMatchers(
                    "/api/client/reports",
                    "/api/client/reports/**"
                ).hasRole("CLIENT")

                .requestMatchers(
                    "/api/client/account",
                    "/api/client/account/**"
                ).hasRole("CLIENT")

                .requestMatchers(
                    "/api/client/notifications",
                    "/api/client/notifications/**"
                ).hasRole("CLIENT")

                .requestMatchers(
                    "/api/auth/me",
                    "/api/auth/logout",
                    "/api/auth/activity",
                    "/api/clients/**",
                    "/api/team-members/**",
                    "/api/invitations/**"
                ).authenticated()

                .anyRequest().denyAll()
            )

            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable());

        return http.build();
    }
}
