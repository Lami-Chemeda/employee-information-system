package com.eims.api.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RootController {

    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    public String home() {
        return """
                <!doctype html>
                <html lang="en">
                <head><meta charset="utf-8"><title>EIS v2.0 API Server</title></head>
                <body style="font-family:system-ui,sans-serif;padding:2.5rem;background:#f8fafc;color:#0f172a">
                  <h2>Employee Information System (EIS v2.0) — Backend API</h2>
                  <p>The Spring Boot REST API is running on port <strong>8080</strong>.</p>
                  <ul>
                    <li>Open Web UI (React Frontend): <a href="http://localhost:5173">http://localhost:5173</a></li>
                    <li>Interactive Swagger API Docs: <a href="/swagger-ui.html">/swagger-ui.html</a></li>
                    <li>Health Check: <a href="/api/health">/api/health</a></li>
                  </ul>
                </body>
                </html>
                """;
    }
}
