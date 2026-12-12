package com.cardice.cardice_backend.config;

import com.cardice.cardice_backend.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Exigeix un token Bearer a tots els endpoints menys registre, login i documentació. */
@Configuration
public class AuthConfig implements WebMvcConfigurer {

    private final AuthService authService;

    public AuthConfig(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
                    return true;
                }
                request.setAttribute("currentUser", authService.authenticate(request.getHeader("Authorization")));
                return true;
            }
        }).addPathPatterns("/**")
                .excludePathPatterns("/auth/register", "/auth/login",
                        "/auth/forgot-password", "/auth/reset-password", "/error", "/claim/**", "/invites/**",
                        "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**");
    }
}
