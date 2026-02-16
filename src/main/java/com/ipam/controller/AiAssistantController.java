package com.ipam.controller;

import com.ipam.service.AiAssistantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/ai")
@Tag(name = "AI Assistant", description = "Optional local LLM-powered assistant (security-hardened)")
public class AiAssistantController {

    private static final Logger log = LoggerFactory.getLogger(AiAssistantController.class);

    private final AiAssistantService aiService;

    public AiAssistantController(AiAssistantService aiService) {
        this.aiService = aiService;
    }

    /**
     * Check if the local LLM (Ollama) is available.
     */
    @GetMapping("/status")
    @Operation(summary = "Check AI status", description = "Returns whether the local LLM is available")
    public ResponseEntity<Map<String, Object>> getStatus() {
        boolean available = aiService.isAvailable();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("available", available);
        response.put("message", available
                ? "AI assistant is online (local LLM — security hardened)"
                : "AI assistant is offline — start Ollama to enable");
        response.put("security", Map.of(
                "model", "ipam-guard (custom fine-tuned)",
                "inputSanitization", true,
                "promptInjectionDefense", true,
                "actionWhitelist", true,
                "parameterValidation", true,
                "antiExfiltration", true,
                "rateLimiting", "10 req/min",
                "dataPrivacy", "100% local — no data leaves this machine"));
        return ResponseEntity.ok(response);
    }

    /**
     * Send a chat message to the AI. Security-hardened with rate limiting,
     * input validation, and audit logging.
     */
    @PostMapping("/chat")
    @Operation(summary = "Chat with AI", description = "Send a message and receive a validated action plan")
    public ResponseEntity<Map<String, Object>> chat(
            @RequestBody Map<String, Object> request,
            HttpServletRequest httpRequest) {

        String message = (String) request.getOrDefault("message", "");

        // Session ID for rate limiting
        String sessionId = httpRequest.getRemoteAddr();

        // Audit log the request
        log.info("AI_CHAT [session={}] query=\"{}\"", sessionId,
                message.length() > 80 ? message.substring(0, 80) + "..." : message);

        @SuppressWarnings("unchecked")
        List<Map<String, String>> history = (List<Map<String, String>>) request.getOrDefault("history", List.of());

        Map<String, Object> result = aiService.chat(message, history, sessionId);

        // Audit log the action
        String action = String.valueOf(result.getOrDefault("action", "unknown"));
        boolean safe = Boolean.TRUE.equals(result.get("safe"));
        log.info("AI_ACTION [session={}] action={} safe={}", sessionId, action, safe);

        return ResponseEntity.ok(result);
    }
}
