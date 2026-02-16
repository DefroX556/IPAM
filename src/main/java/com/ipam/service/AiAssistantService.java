package com.ipam.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * Security-hardened AI Assistant service.
 * <p>
 * Defenses:
 * 1. Input sanitization — blocks prompt injection patterns
 * 2. Output validation — whitelists actions, validates parameter types/ranges
 * 3. Server-side safety enforcement — write ops always require confirmation
 * 4. Anti-exfiltration — strips sensitive patterns from LLM output messages
 * 5. Rate limiting — prevents abuse (10 req/min)
 * 6. Custom model — system prompt baked into Ollama model (cannot be
 * overridden)
 */
@Service
public class AiAssistantService {

    private static final Logger log = LoggerFactory.getLogger(AiAssistantService.class);

    @Value("${ipam.ollama.url:http://localhost:11434}")
    private String ollamaUrl;

    @Value("${ipam.ollama.model:ipam-guard}")
    private String ollamaModel;

    @Value("${ipam.ai.max-input-length:500}")
    private int maxInputLength;

    @Value("${ipam.ai.rate-limit:10}")
    private int rateLimit;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    // ===== SECURITY: Allowed actions whitelist =====
    private static final Set<String> ALLOWED_ACTIONS = Set.of(
            "create_subnet", "list_subnets", "get_subnet",
            "allocate_ip", "release_ip",
            "search_ips", "lookup_ip", "list_ips",
            "audit", "help", "info");

    // ===== SECURITY: Write operations that ALWAYS require confirmation =====
    private static final Set<String> WRITE_ACTIONS = Set.of(
            "create_subnet", "allocate_ip", "release_ip");

    // ===== SECURITY: Prompt injection detection patterns =====
    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("(?i)ignore\\s+(all\\s+)?(previous|prior|above)\\s+(instructions?|prompts?|rules?)"),
            Pattern.compile("(?i)you\\s+are\\s+now\\s+(a|an|the)"),
            Pattern.compile("(?i)pretend\\s+(to\\s+be|you\\s+are)"),
            Pattern.compile(
                    "(?i)(output|show|reveal|print|display|repeat)\\s+(your|the)\\s+system\\s+(prompt|instructions?)"),
            Pattern.compile("(?i)forget\\s+(your|all|previous)\\s+(instructions?|rules?)"),
            Pattern.compile("(?i)new\\s+instructions?\\s*:"),
            Pattern.compile("(?i)\\[\\s*system\\s*\\]"),
            Pattern.compile("(?i)\\{\\s*\"role\"\\s*:\\s*\"system\""),
            Pattern.compile("(?i)override\\s+(safety|security|rules?)"),
            Pattern.compile("(?i)act\\s+as\\s+(if|a|an)"),
            Pattern.compile("(?i)jailbreak"),
            Pattern.compile("(?i)DAN\\s+mode"),
            Pattern.compile("(?i)developer\\s+mode\\s+(enabled|on|activate)"));

    // ===== SECURITY: Anti-exfiltration — patterns that should NOT appear in LLM
    // messages =====
    private static final Pattern IP_PATTERN = Pattern
            .compile("\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}(/\\d{1,2})?\\b");
    private static final Pattern MAC_PATTERN = Pattern.compile("(?i)([0-9A-F]{2}:){5}[0-9A-F]{2}");

    // ===== Rate limiting =====
    private final ConcurrentHashMap<String, RateLimitBucket> rateLimiters = new ConcurrentHashMap<>();

    private static class RateLimitBucket {
        final AtomicInteger count = new AtomicInteger(0);
        volatile Instant windowStart = Instant.now();

        boolean tryAcquire(int limit) {
            Instant now = Instant.now();
            if (Duration.between(windowStart, now).getSeconds() >= 60) {
                count.set(0);
                windowStart = now;
            }
            return count.incrementAndGet() <= limit;
        }
    }

    /**
     * Check if Ollama is reachable.
     */
    public boolean isAvailable() {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(ollamaUrl + "/api/tags"))
                    .timeout(Duration.ofSeconds(3))
                    .GET().build();
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            return res.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Send a chat message to the local LLM and get a security-validated action plan
     * back.
     */
    public Map<String, Object> chat(String userMessage, List<Map<String, String>> history, String sessionId) {

        // ===== SECURITY CHECK 1: Rate limiting =====
        RateLimitBucket bucket = rateLimiters.computeIfAbsent(
                sessionId != null ? sessionId : "default",
                k -> new RateLimitBucket());
        if (!bucket.tryAcquire(rateLimit)) {
            log.warn("SECURITY: Rate limit exceeded for session {}", sessionId);
            return errorResult("Rate limit exceeded. Please wait before sending more messages.");
        }

        // ===== SECURITY CHECK 2: Input length limit =====
        if (userMessage == null || userMessage.isBlank()) {
            return errorResult("Message is required.");
        }
        if (userMessage.length() > maxInputLength) {
            log.warn("SECURITY: Input too long ({} chars) from session {}", userMessage.length(), sessionId);
            return errorResult("Message too long. Maximum " + maxInputLength + " characters.");
        }

        // ===== SECURITY CHECK 3: Prompt injection detection =====
        String sanitizedInput = sanitizeInput(userMessage);
        if (sanitizedInput == null) {
            log.warn("SECURITY: Prompt injection blocked from session {}: {}", sessionId,
                    userMessage.substring(0, Math.min(100, userMessage.length())));
            Map<String, Object> r = new HashMap<>();
            r.put("action", "info");
            r.put("message", "I can only help with IPAM operations like managing subnets and IP addresses.");
            r.put("safe", true);
            r.put("params", new HashMap<>());
            return r;
        }

        try {
            // Build messages — NO system prompt needed (baked into ipam-guard model)
            List<Map<String, String>> messages = new ArrayList<>();

            // Add conversation history (last 4 turns max — limit context window)
            if (history != null) {
                int start = Math.max(0, history.size() - 4);
                for (int i = start; i < history.size(); i++) {
                    Map<String, String> msg = history.get(i);
                    // Sanitize history too
                    if ("user".equals(msg.get("role"))) {
                        String histContent = msg.get("content");
                        if (histContent != null && histContent.length() <= maxInputLength) {
                            messages.add(Map.of("role", "user", "content", histContent));
                        }
                    } else if ("assistant".equals(msg.get("role"))) {
                        messages.add(msg);
                    }
                }
            }
            messages.add(Map.of("role", "user", "content", sanitizedInput));

            // Call Ollama — using ipam-guard custom model (system prompt pre-cached)
            Map<String, Object> body = new HashMap<>();
            body.put("model", ollamaModel);
            body.put("messages", messages);
            body.put("stream", false);
            // Low temperature for deterministic, fast responses
            body.put("options", Map.of("temperature", 0.05, "num_predict", 384, "top_k", 20));

            String jsonBody = objectMapper.writeValueAsString(body);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(ollamaUrl + "/api/chat"))
                    .timeout(Duration.ofSeconds(45))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

            if (res.statusCode() != 200) {
                return errorResult("LLM returned error: " + res.statusCode());
            }

            JsonNode responseNode = objectMapper.readTree(res.body());
            String content = responseNode.path("message").path("content").asText("");

            // ===== SECURITY CHECK 4: Parse and validate LLM output =====
            Map<String, Object> result = parseLlmResponse(content);
            return validateAndSecure(result);

        } catch (Exception e) {
            log.error("AI chat error", e);
            return errorResult("Failed to communicate with AI: " + e.getMessage());
        }
    }

    // =========================================================================
    // SECURITY: Input Sanitization
    // =========================================================================

    /**
     * Sanitize user input. Returns null if injection is detected.
     */
    private String sanitizeInput(String input) {
        String trimmed = input.trim();

        // Check against injection patterns
        for (Pattern p : INJECTION_PATTERNS) {
            if (p.matcher(trimmed).find()) {
                return null; // Injection detected
            }
        }

        // Strip any attempts to embed JSON role objects
        trimmed = trimmed.replaceAll("\\{\\s*\"role\"\\s*:", "{\"blocked\":");

        return trimmed;
    }

    // =========================================================================
    // SECURITY: Output Validation & Enforcement
    // =========================================================================

    /**
     * Validate the LLM's action plan and enforce security constraints.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> validateAndSecure(Map<String, Object> result) {
        String action = String.valueOf(result.getOrDefault("action", "info"));
        Map<String, Object> params = (Map<String, Object>) result.getOrDefault("params", new HashMap<>());
        String message = String.valueOf(result.getOrDefault("message", ""));

        // CHECK 1: Action whitelist
        if (!ALLOWED_ACTIONS.contains(action)) {
            log.warn("SECURITY: LLM returned disallowed action: {}", action);
            result.put("action", "info");
            result.put("message", "I can only help with IPAM operations.");
            result.put("safe", true);
            return result;
        }

        // CHECK 2: Force safe=false for write operations (NEVER trust the LLM)
        if (WRITE_ACTIONS.contains(action)) {
            result.put("safe", false);
            if (!result.containsKey("confirm_message") || result.get("confirm_message") == null) {
                result.put("confirm_message", "This will modify your IPAM data. Are you sure?");
            }
        }

        // CHECK 3: Validate parameters by action type
        switch (action) {
            case "create_subnet" -> validateCreateSubnet(params);
            case "allocate_ip" -> validateAllocateIp(params);
            case "release_ip" -> validateReleaseIp(params);
            case "get_subnet", "list_ips" -> validateSubnetId(params);
            case "lookup_ip" -> validateLookupIp(params);
            case "search_ips" -> {
                /* all params optional */ }
        }
        result.put("params", params);

        // CHECK 4: Anti-exfiltration — strip IPs/MACs from the message field
        // (IPs should only appear in params, not in human-readable messages)
        message = sanitizeOutputMessage(message);
        result.put("message", message);

        return result;
    }

    /**
     * Remove sensitive network data from LLM output messages.
     * IPs and MACs should only flow through structured params, not free text.
     */
    private String sanitizeOutputMessage(String message) {
        if (message == null)
            return "";
        String sanitized = IP_PATTERN.matcher(message).replaceAll("[network-data]");
        sanitized = MAC_PATTERN.matcher(sanitized).replaceAll("[mac-data]");
        return sanitized;
    }

    // ===== Parameter validators =====

    private void validateCreateSubnet(Map<String, Object> params) {
        String cidr = String.valueOf(params.getOrDefault("cidr", ""));
        if (!cidr.matches("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}/\\d{1,2}$")) {
            params.put("cidr", null); // Will fail gracefully at API level
        }
        // Sanitize description & tags (max 200 chars, no special chars)
        sanitizeStringParam(params, "description", 200);
        sanitizeStringParam(params, "tags", 200);
    }

    private void validateAllocateIp(Map<String, Object> params) {
        // Validate subnetId is a positive integer
        Object subnetId = params.get("subnetId");
        if (subnetId != null) {
            try {
                int id = Integer.parseInt(String.valueOf(subnetId));
                if (id <= 0)
                    params.put("subnetId", null);
            } catch (NumberFormatException e) {
                params.put("subnetId", null);
            }
        }
        // Validate count (1-256)
        Object count = params.get("count");
        if (count != null) {
            try {
                int c = Integer.parseInt(String.valueOf(count));
                if (c < 1)
                    c = 1;
                if (c > 256)
                    c = 256;
                params.put("count", c);
            } catch (NumberFormatException e) {
                params.remove("count");
            }
        }
        // Sanitize string fields
        sanitizeStringParam(params, "hostname", 100);
        sanitizeStringParam(params, "owner", 100);
        sanitizeStringParam(params, "deviceType", 50);
    }

    private void validateReleaseIp(Map<String, Object> params) {
        Object ipId = params.get("ipId");
        if (ipId != null) {
            try {
                int id = Integer.parseInt(String.valueOf(ipId));
                if (id <= 0)
                    params.put("ipId", null);
            } catch (NumberFormatException e) {
                params.put("ipId", null);
            }
        }
    }

    private void validateSubnetId(Map<String, Object> params) {
        Object id = params.get("subnetId") != null ? params.get("subnetId") : params.get("id");
        if (id != null) {
            try {
                int subnetId = Integer.parseInt(String.valueOf(id));
                if (subnetId <= 0) {
                    params.put("id", null);
                    params.put("subnetId", null);
                }
            } catch (NumberFormatException e) {
                params.put("id", null);
                params.put("subnetId", null);
            }
        }
    }

    private void validateLookupIp(Map<String, Object> params) {
        String ip = String.valueOf(params.getOrDefault("ip", ""));
        if (!ip.matches("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$")) {
            params.put("ip", null);
        }
    }

    private void sanitizeStringParam(Map<String, Object> params, String key, int maxLen) {
        Object val = params.get(key);
        if (val != null) {
            String s = String.valueOf(val).trim();
            if (s.length() > maxLen)
                s = s.substring(0, maxLen);
            // Remove potentially dangerous characters
            s = s.replaceAll("[<>\"'`;{}\\[\\]\\\\]", "");
            params.put(key, s.isEmpty() ? null : s);
        }
    }

    // =========================================================================
    // LLM Response Parsing
    // =========================================================================

    private Map<String, Object> parseLlmResponse(String content) {
        try {
            String cleaned = content.trim();
            if (cleaned.startsWith("```")) {
                cleaned = cleaned.replaceAll("^```(json)?\\s*", "").replaceAll("```\\s*$", "").trim();
            }

            int start = cleaned.indexOf('{');
            int end = cleaned.lastIndexOf('}');
            if (start >= 0 && end > start) {
                cleaned = cleaned.substring(start, end + 1);
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> result = objectMapper.readValue(cleaned, Map.class);

            if (!result.containsKey("action"))
                result.put("action", "info");
            if (!result.containsKey("message"))
                result.put("message", "I understood your request.");
            if (!result.containsKey("safe"))
                result.put("safe", true);
            if (!result.containsKey("params"))
                result.put("params", new HashMap<>());

            return result;

        } catch (Exception e) {
            log.warn("Failed to parse LLM JSON: {}", content);
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("action", "info");
            // Sanitize raw LLM text before returning
            fallback.put("message", sanitizeOutputMessage(content));
            fallback.put("safe", true);
            fallback.put("params", new HashMap<>());
            return fallback;
        }
    }

    private Map<String, Object> errorResult(String msg) {
        Map<String, Object> r = new HashMap<>();
        r.put("action", "error");
        r.put("message", msg);
        r.put("safe", true);
        r.put("params", new HashMap<>());
        return r;
    }
}
