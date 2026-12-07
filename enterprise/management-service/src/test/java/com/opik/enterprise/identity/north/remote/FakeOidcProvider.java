package com.opik.enterprise.identity.north.remote;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Southbound stand-in for an external OIDC provider: a local HTTP server exposing the token and userinfo endpoints.
 * Codes are registered per test with the user claims they should answer.
 */
final class FakeOidcProvider implements AutoCloseable {

    static final String CLIENT_ID = "opik-enterprise";
    static final String CLIENT_SECRET = "test-client-secret";

    private final HttpServer server;
    private final Map<String, String> claimsByCode = new ConcurrentHashMap<>();
    private final Map<String, String> claimsByAccessToken = new ConcurrentHashMap<>();
    private final List<String> tokenRequests = new CopyOnWriteArrayList<>();

    FakeOidcProvider() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/token", this::token);
        server.createContext("/userinfo", this::userinfo);
        server.start();
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** The provider will answer this authorization code with these userinfo claims (a JSON object). */
    void issueCode(String code, String userinfoJson) {
        claimsByCode.put(code, userinfoJson);
    }

    List<String> tokenRequests() {
        return tokenRequests;
    }

    private void token(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        tokenRequests.add(body);
        String code = formValue(body, "code");
        String claims = code == null ? null : claimsByCode.remove(code);
        if (claims == null) {
            respond(exchange, 400, "{\"error\":\"invalid_grant\"}");
            return;
        }
        String accessToken = "at-" + code;
        claimsByAccessToken.put(accessToken, claims);
        respond(exchange, 200, "{\"access_token\":\"" + accessToken + "\",\"token_type\":\"Bearer\"}");
    }

    private void userinfo(HttpExchange exchange) throws IOException {
        String authorization = exchange.getRequestHeaders().getFirst("Authorization");
        String claims = authorization == null ? null
                : claimsByAccessToken.get(authorization.replaceFirst("^Bearer ", ""));
        if (claims == null) {
            respond(exchange, 401, "{\"error\":\"invalid_token\"}");
            return;
        }
        respond(exchange, 200, claims);
    }

    private static String formValue(String body, String name) {
        for (String pair : body.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts[0].equals(name) && parts.length == 2) {
                return java.net.URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
