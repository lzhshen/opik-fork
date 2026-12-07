package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.Authentication;
import com.opik.enterprise.identity.south.port.EmployeeProfile;
import com.opik.enterprise.identity.south.port.IdentityProviderPort;
import com.opik.enterprise.identity.south.port.SignInFailure;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

/** Identity source for dev/test environments: a standard OIDC provider, authorization-code flow (Q1). */
class OidcIdentityProviderAdapter implements IdentityProviderPort {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT =
            new ParameterizedTypeReference<>() {
            };

    private final IdentitySourceProperties.Oidc settings;
    private final RestClient http;

    OidcIdentityProviderAdapter(IdentitySourceProperties.Oidc settings) {
        this.settings = requireComplete(settings);
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(settings.timeout()).build());
        requestFactory.setReadTimeout(settings.timeout());
        this.http = RestClient.builder().requestFactory(requestFactory).build();
    }

    @Override
    public URI signInPage(String state, String accountHint) {
        UriComponentsBuilder page = UriComponentsBuilder.fromUriString(settings.authorizationUri())
                .queryParam("response_type", "code")
                .queryParam("client_id", settings.clientId())
                .queryParam("redirect_uri", settings.redirectUri())
                .queryParam("scope", settings.scope())
                .queryParam("state", state);
        if (accountHint != null && !accountHint.isBlank()) {
            page.queryParam("login_hint", accountHint);
        }
        return page.encode().build().toUri();
    }

    /** Exchanges the authorization code for an access token, then reads who signed in from the userinfo endpoint. */
    @Override
    public Authentication authenticate(Map<String, String> callbackParameters) {
        String code = callbackParameters.get("code");
        if (code == null || code.isBlank() || callbackParameters.containsKey("error")) {
            return rejected();
        }
        try {
            Map<String, Object> token = http.post()
                    .uri(settings.tokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(tokenRequest(code))
                    .retrieve()
                    .body(JSON_OBJECT);
            Object accessToken = token == null ? null : token.get("access_token");
            if (!(accessToken instanceof String bearer) || bearer.isBlank()) {
                return rejected();
            }
            Map<String, Object> claims = http.get()
                    .uri(settings.userinfoUri())
                    .headers(headers -> headers.setBearerAuth(bearer))
                    .retrieve()
                    .body(JSON_OBJECT);
            return profileOf(claims);
        } catch (RestClientResponseException e) {
            return rejected();
        } catch (ResourceAccessException e) {
            return new Authentication.Failed(SignInFailure.TIMED_OUT, null);
        }
    }

    private MultiValueMap<String, String> tokenRequest(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", settings.redirectUri());
        form.add("client_id", settings.clientId());
        form.add("client_secret", settings.clientSecret());
        return form;
    }

    private Authentication profileOf(Map<String, Object> claims) {
        if (claims == null || !(claims.get(settings.accountClaim()) instanceof String account) || account.isBlank()) {
            return rejected();
        }
        String name = claims.get(settings.nameClaim()) instanceof String value && !value.isBlank() ? value : account;
        String department = claims.get(settings.departmentClaim()) instanceof String value ? value : "";
        return new Authentication.Authenticated(new EmployeeProfile(account, name, department));
    }

    private static Authentication rejected() {
        return new Authentication.Failed(SignInFailure.REJECTED, null);
    }

    private static IdentitySourceProperties.Oidc requireComplete(IdentitySourceProperties.Oidc settings) {
        if (settings == null || Stream.of(settings.authorizationUri(), settings.tokenUri(), settings.userinfoUri(),
                settings.clientId(), settings.clientSecret(), settings.redirectUri())
                .anyMatch(value -> value == null || value.isBlank())) {
            throw new IllegalStateException("Identity provider adapter 'oidc' needs enterprise.identity.oidc."
                    + "{authorization-uri, token-uri, userinfo-uri, client-id, client-secret, redirect-uri}");
        }
        return settings;
    }
}
