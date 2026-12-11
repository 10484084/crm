package com.anfu.crm.security;

import com.anfu.crm.common.enums.UserStatus;
import com.anfu.crm.module.user.entity.SysUser;
import com.anfu.crm.module.user.mapper.SysUserMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final SysUserMapper userMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                Claims claims = jwtService.parse(token);
                Long userId = Long.valueOf(claims.getSubject());
                SysUser user = userMapper.selectById(userId);
                int tokenVersion = claims.get("tv", Integer.class) == null ? 0 : claims.get("tv", Integer.class);
                if (user != null
                        && UserStatus.ACTIVE.name().equals(user.getStatus())
                        && (user.getTokenVersion() == null ? 0 : user.getTokenVersion()) == tokenVersion) {
                    AuthPrincipal principal = new AuthPrincipal(
                            user.getId(), user.getPhone(), user.getName(), user.getRole(), tokenVersion);
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException ignored) {
                // 令牌无效时交由 SecurityConfig 的入口点返回 401
            }
        }
        filterChain.doFilter(request, response);
    }
}
