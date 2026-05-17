package com.securefirst.appone.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class TestController {

    /**
     * Public endpoint — accessible without authentication.
     * GET /api/public/hello
     */
    @GetMapping("/public/hello")
    public Map<String, String> publicHello() {
        Map<String, String> response = new HashMap<>();
        response.put("message", "Hello from a PUBLIC endpoint! No authentication required.");
        return response;
    }

    /**
     * Secured endpoint — requires a valid Keycloak token.
     * GET /api/secured/hello
     */
    @GetMapping("/secured/hello")
    public Map<String, String> securedHello() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Map<String, String> response = new HashMap<>();
        response.put("message", "Hello from a SECURED endpoint!");
        response.put("authenticatedUser", auth.getName());
        return response;
    }

    /**
     * Admin-only endpoint — requires the 'admin' role.
     * GET /api/admin/hello
     */
    @GetMapping("/admin/hello")
    @PreAuthorize("hasRole('admin')")
    public Map<String, String> adminHello() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Map<String, String> response = new HashMap<>();
        response.put("message", "Hello from an ADMIN-only endpoint!");
        response.put("authenticatedUser", auth.getName());
        return response;
    }
}
