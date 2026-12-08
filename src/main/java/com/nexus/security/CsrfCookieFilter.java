package com.nexus.security;

import java.io.IOException;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Spring Security 6 creates the CSRF token lazily. Reading it here makes sure every response
 * (including the login page) carries the XSRF-TOKEN cookie, so the browser can send it back
 * in the X-XSRF-TOKEN header on the next POST.
 *
 * Not a Spring bean on purpose: it is added only to the security filter chain (SecurityConfig).
 */
public class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (token != null) {
            token.getToken(); // forces the cookie to be written
        }
        chain.doFilter(request, response);
    }
}
