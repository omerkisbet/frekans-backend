package com.frekans.backend.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import jakarta.servlet.DispatcherType;
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {

        http
                // Geçici: Yalnızca mobil JSON API'si kullanılıyor.
                // Tarayıcı oturumu eklendiğinde CSRF politikasını yeniden değerlendir.
                .csrf(AbstractHttpConfigurer::disable)

                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(authorize -> authorize

                        // Hata yanıtlarının işlenmesine izin ver.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()

                        // GEÇİCİ: Cihaz doğrulaması henüz eklenmedi.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/sos"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/relay-events"
                        ).permitAll()

                        // Diğer bütün normal istekler kapalı.
                        .anyRequest().denyAll()
                );

        return http.build();
    }
}