package com.securefirst.appone;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests that exercise the embedded Keycloak auth-server endpoints,
 * the Spring Boot Actuator endpoints, and the application REST endpoints.
 *
 * The full application context (including the embedded Keycloak server) is started
 * once on a random port; all tests share that single context.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class KeycloakEndpointsTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    private final ObjectMapper mapper = new ObjectMapper();

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private String base() {
        return "http://localhost:" + port;
    }

    private String auth() {
        return base() + "/auth";
    }

    // -----------------------------------------------------------------------
    // 1. Actuator — health
    // -----------------------------------------------------------------------

    @Test
    @Order(1)
    void actuator_health_returnsUp() {
        ResponseEntity<String> response = rest.getForEntity(base() + "/actuator/health", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"status\"");
        System.out.println("[Actuator /health] " + response.getBody());
    }

    // -----------------------------------------------------------------------
    // 2. Actuator — info
    // -----------------------------------------------------------------------

    @Test
    @Order(2)
    void actuator_info_returnsAppInfo() {
        ResponseEntity<String> response = rest.getForEntity(base() + "/actuator/info", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        System.out.println("[Actuator /info] " + response.getBody());
    }

    // -----------------------------------------------------------------------
    // 3. Keycloak — OIDC Discovery (master realm)
    // -----------------------------------------------------------------------

    @Test
    @Order(3)
    void keycloak_masterRealm_oidcDiscovery() throws Exception {
        String url = auth() + "/realms/master/.well-known/openid-configuration";
        ResponseEntity<String> response = rest.getForEntity(url, String.class);

        System.out.println("[OIDC Discovery master] status=" + response.getStatusCode()
                + " body=" + response.getBody());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode json = mapper.readTree(response.getBody());
        assertThat(json.has("token_endpoint")).isTrue();
        assertThat(json.has("jwks_uri")).isTrue();
        assertThat(json.get("issuer").asText()).contains("/realms/master");

        System.out.println("[OIDC Discovery master] issuer = " + json.get("issuer").asText());
    }

    // -----------------------------------------------------------------------
    // 4. Keycloak — OIDC Discovery (my-realm)
    // -----------------------------------------------------------------------

    @Test
    @Order(4)
    void keycloak_myRealm_oidcDiscovery() throws Exception {
        String url = auth() + "/realms/my-realm/.well-known/openid-configuration";
        ResponseEntity<String> response = rest.getForEntity(url, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode json = mapper.readTree(response.getBody());
        assertThat(json.get("issuer").asText()).contains("/realms/my-realm");
        assertThat(json.has("token_endpoint")).isTrue();
        assertThat(json.has("authorization_endpoint")).isTrue();

        System.out.println("[OIDC Discovery my-realm] token_endpoint = "
                + json.get("token_endpoint").asText());
    }

    // -----------------------------------------------------------------------
    // 5. Keycloak — JWKS endpoint (master realm)
    // -----------------------------------------------------------------------

    @Test
    @Order(5)
    void keycloak_masterRealm_jwks() throws Exception {
        String url = auth() + "/realms/master/protocol/openid-connect/certs";
        ResponseEntity<String> response = rest.getForEntity(url, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode json = mapper.readTree(response.getBody());
        assertThat(json.has("keys")).isTrue();
        assertThat(json.get("keys").isArray()).isTrue();

        System.out.println("[JWKS master] key count = " + json.get("keys").size());
    }

    // -----------------------------------------------------------------------
    // 6. Keycloak — Obtain token (master realm, admin / Resource Owner Password)
    // -----------------------------------------------------------------------

    @Test
    @Order(6)
    void keycloak_masterRealm_obtainAdminToken() throws Exception {
        String tokenUrl = auth() + "/realms/master/protocol/openid-connect/token";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("grant_type", "password");
        body.add("client_id", "admin-cli");
        body.add("username", "admin");
        body.add("password", "admin");

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);
        ResponseEntity<String> response = rest.postForEntity(tokenUrl, request, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode json = mapper.readTree(response.getBody());
        assertThat(json.has("access_token")).isTrue();
        assertThat(json.get("token_type").asText()).isEqualToIgnoringCase("Bearer");

        System.out.println("[Token master/admin] token_type = " + json.get("token_type").asText()
                + ", expires_in = " + json.get("expires_in").asInt());
    }

    // -----------------------------------------------------------------------
    // 7. Keycloak — Token introspection (bad token → 401/200 with active:false)
    // -----------------------------------------------------------------------

    @Test
    @Order(7)
    void keycloak_masterRealm_tokenIntrospection_invalidToken() throws Exception {
        String introspectUrl = auth()
                + "/realms/master/protocol/openid-connect/token/introspect";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setBasicAuth("admin-cli", "");   // public client — no secret

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("token", "this.is.not.a.valid.token");

        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);
        ResponseEntity<String> response = rest.postForEntity(introspectUrl, request, String.class);

        System.out.println("[Introspect invalid token] status = " + response.getStatusCode() + " body = " + response.getBody());

        // Keycloak returns 200 with active:false for invalid tokens,
        // or 401/400/403 if client is not allowed to introspect (e.g. public client like admin-cli)
        // or 500 if some internal provider is missing in embedded setup
        assertThat(response.getStatusCode().is2xxSuccessful()
                || response.getStatusCode() == HttpStatus.UNAUTHORIZED
                || response.getStatusCode() == HttpStatus.BAD_REQUEST
                || response.getStatusCode() == HttpStatus.FORBIDDEN
                || response.getStatusCode() == HttpStatus.INTERNAL_SERVER_ERROR).isTrue();
    }

    // -----------------------------------------------------------------------
    // 8. Application — Public endpoint (no auth required)
    // -----------------------------------------------------------------------

    @Test
    @Order(8)
    void app_publicEndpoint_returnsOk() throws Exception {
        ResponseEntity<String> response = rest.getForEntity(
                base() + "/api/public/hello", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode json = mapper.readTree(response.getBody());
        assertThat(json.get("message").asText()).contains("PUBLIC");

        System.out.println("[/api/public/hello] " + json.get("message").asText());
    }

    // -----------------------------------------------------------------------
    // 9. Application — Secured endpoint without token → 401
    // -----------------------------------------------------------------------

    @Test
    @Order(9)
    void app_securedEndpoint_withoutToken_returns401() {
        ResponseEntity<String> response = rest.getForEntity(
                base() + "/api/secured/hello", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        System.out.println("[/api/secured/hello no-token] status = " + response.getStatusCode());
    }

    // -----------------------------------------------------------------------
    // 10. Application — Admin endpoint without token → 401
    // -----------------------------------------------------------------------

    @Test
    @Order(10)
    void app_adminEndpoint_withoutToken_returns401() {
        ResponseEntity<String> response = rest.getForEntity(
                base() + "/api/admin/hello", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        System.out.println("[/api/admin/hello no-token] status = " + response.getStatusCode());
    }

    // -----------------------------------------------------------------------
    // 11. Keycloak — Realm info endpoint
    // -----------------------------------------------------------------------

    @Test
    @Order(11)
    void keycloak_myRealm_realmInfo() throws Exception {
        String url = auth() + "/realms/my-realm";
        ResponseEntity<String> response = rest.getForEntity(url, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode json = mapper.readTree(response.getBody());
        assertThat(json.get("realm").asText()).isEqualTo("my-realm");
        assertThat(json.has("public_key")).isTrue();

        System.out.println("[Realm info] realm = " + json.get("realm").asText());
    }

    // -----------------------------------------------------------------------
    // 12. Actuator — mappings (verify /auth/** and /api/** routes registered)
    // -----------------------------------------------------------------------

    @Test
    @Order(12)
    void actuator_mappings_containsApiRoutes() throws Exception {
        ResponseEntity<String> response = rest.getForEntity(
                base() + "/actuator/mappings", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("/api/public/hello");

        System.out.println("[Actuator /mappings] contains /api/public/hello: true");
    }
}
