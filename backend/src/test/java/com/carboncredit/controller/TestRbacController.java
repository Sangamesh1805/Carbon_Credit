package com.carboncredit.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Controller strictly for testing role-based access control and protected route patterns.
 * Exists only in the test classpath.
 */
@RestController
@RequestMapping("/api")
public class TestRbacController {

    @GetMapping("/admin/ping")
    public ResponseEntity<Map<String, String>> adminPing() {
        return ResponseEntity.ok(Map.of("message", "admin-access-granted"));
    }

    @GetMapping("/company/ping")
    public ResponseEntity<Map<String, String>> companyPing() {
        return ResponseEntity.ok(Map.of("message", "company-access-granted"));
    }

    @GetMapping("/other-protected/ping")
    public ResponseEntity<Map<String, String>> protectedPing() {
        return ResponseEntity.ok(Map.of("message", "authenticated-access-granted"));
    }
}
