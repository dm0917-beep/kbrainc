package com.kbrainc.homepage.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** BMS가 보낸 공유 키, 직원 ID, 역할을 확인한다. 하나라도 없으면 인증하지 않는다. */
class BmsAuthenticationFilter extends OncePerRequestFilter {

    static final String KEY_HEADER = "X-Api-Key";
    static final String ACTOR_HEADER = "X-Actor-Id";
    static final String ROLES_HEADER = "X-Actor-Roles";

    private static final int MIN_KEY_LENGTH = 32;
    private static final int MAX_ACTOR_LENGTH = 100;
    private static final Set<String> KNOWN_ROLES =
            Set.of(SecurityConfig.AUTHOR, SecurityConfig.PUBLISHER, SecurityConfig.INQUIRY);

    private final byte[] apiKey;

    // 설정 검증 애너테이션을 쓰면 오류 메시지에 키가 그대로 나오므로 여기서 확인한다.
    BmsAuthenticationFilter(String apiKey) {
        if (apiKey.length() < MIN_KEY_LENGTH) {
            throw new IllegalStateException("HOMEPAGE_ADMIN_API_KEY는 " + MIN_KEY_LENGTH + "자 이상이어야 합니다.");
        }
        this.apiKey = apiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getHeader(KEY_HEADER);
        String actor = request.getHeader(ACTOR_HEADER);
        String roles = request.getHeader(ROLES_HEADER);

        if (key != null && roles != null && isValidActor(actor)
                && MessageDigest.isEqual(apiKey, key.getBytes(StandardCharsets.UTF_8))) {
            List<SimpleGrantedAuthority> authorities = Arrays.stream(roles.split(","))
                    .map(String::trim)
                    .filter(KNOWN_ROLES::contains)
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(actor, null, authorities));
            SecurityContextHolder.setContext(context);
        }
        chain.doFilter(request, response);
    }

    private static boolean isValidActor(String actor) {
        return actor != null && !actor.isBlank() && actor.length() <= MAX_ACTOR_LENGTH;
    }
}
