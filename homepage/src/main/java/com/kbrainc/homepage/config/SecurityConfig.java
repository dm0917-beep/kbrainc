package com.kbrainc.homepage.config;

import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 관리용 API는 BMS 서버만 호출한다. 로그인과 직원 권한 확인은 BMS가 하고,
 * 이 서버는 공유 키로 BMS를 확인한 뒤 BMS가 알려준 역할로 접근을 제한한다.
 */
@Configuration
class SecurityConfig {

    static final String AUTHOR = "AUTHOR";
    static final String PUBLISHER = "PUBLISHER";
    static final String INQUIRY = "INQUIRY";

    @Bean
    @Order(1)
    SecurityFilterChain adminApi(HttpSecurity http, HomepageProperties properties) throws Exception {
        return stateless(http.securityMatcher("/api/admin/**"))
                .addFilterBefore(new BmsAuthenticationFilter(properties.admin().apiKey()),
                        UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/admin/inquiries/**").hasRole(INQUIRY)
                        .requestMatchers(GET, "/api/admin/**").hasAnyRole(AUTHOR, PUBLISHER)
                        .requestMatchers(POST, "/api/admin/posts").hasAnyRole(AUTHOR, PUBLISHER)
                        .requestMatchers(PUT, "/api/admin/posts/*").hasAnyRole(AUTHOR, PUBLISHER)
                        .requestMatchers(DELETE, "/api/admin/posts/*").hasAnyRole(AUTHOR, PUBLISHER)
                        .anyRequest().hasRole(PUBLISHER))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain publicSite(HttpSecurity http) throws Exception {
        return stateless(http)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/public/**", "/assets/**", "/error").permitAll()
                        .anyRequest().denyAll())
                .build();
    }

    // 쿠키나 세션으로 인증하지 않으므로 CSRF 토큰이 필요 없다.
    private static HttpSecurity stateless(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }

    // Spring Boot가 기본 계정을 자동으로 만들지 않게 한다.
    @Bean
    UserDetailsService noLocalUsers() {
        return new InMemoryUserDetailsManager();
    }
}
