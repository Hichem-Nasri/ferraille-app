package tn.ferraille.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tn.ferraille.security.JwtAuthFilter;

import java.util.List;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final FerrailleProperties properties;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**", "/actuator/health/**", "/error", "/seo/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/listings", "/api/listings/batch", "/api/listings/{id:\\d+}", "/api/listings/{id:\\d+}/similaires", "/api/pricing/**", "/api/shipping/**", "/uploads/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/listings/{id:\\d+}/contact", "/api/listings/{id:\\d+}/messages",
                                "/api/listings/{id:\\d+}/favorite", "/api/listings/{id:\\d+}/unfavorite").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/visits", "/api/lenteurs").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/plaque").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/listings/{id:\\d+}/conversations").permitAll()
                        .requestMatchers("/api/conversations/{id:\\d+}", "/api/conversations/{id:\\d+}/*").permitAll()
                        .requestMatchers("/api/r/*", "/api/n/*", "/api/ma-demande/*", "/api/ma-demande/*/**", "/api/quick/*", "/api/quick/*/**", "/api/suivi/*", "/api/dispo/*", "/api/dispo/*/*", "/api/commandes", "/api/commandes/*", "/api/commandes/v/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/push/key", "/api/settings").permitAll()
                        .requestMatchers("/api/whatsapp/webhook").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/email/desabonnement").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/push/inbox", "/api/push/unsubscribe", "/api/push/subscribe-guest").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/identify").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/notifications/page-vue").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/requests/{id:\\d+}/offers", "/api/requests/offer-counts", "/api/requests/{id:\\d+}/sellers", "/api/requests/{id:\\d+}/matches").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/requests/{id:\\d+}/sellers/{sellerId:\\d+}/contact").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/feedback").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/stories", "/api/sellers/{id:\\d+}/stories").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/stories/{id:\\d+}/vue", "/api/stories/{id:\\d+}/signaler").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/uploads/demande").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/vin/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/requests/quick").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/requests", "/api/casses", "/api/vehicles", "/api/sellers/{id:\\d+}", "/api/sellers/{id:\\d+}/reviews", "/api/sellers/{id:\\d+}/affiche.png").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.corsOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
