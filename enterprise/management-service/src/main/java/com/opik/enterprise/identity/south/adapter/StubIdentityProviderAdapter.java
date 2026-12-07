package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.Authentication;
import com.opik.enterprise.identity.south.port.IdentityProviderPort;
import com.opik.enterprise.identity.south.port.SignInFailure;
import java.net.URI;
import java.util.Map;
import java.util.Optional;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Identity-source test double (fixtures.md, 替身样例): the sample people sign in straight away without a sign-in
 * page, {@code wu.qiang} is refused, and the source can be arranged to time out.
 */
public class StubIdentityProviderAdapter implements IdentityProviderPort {

    static final String REFUSED_ACCOUNT = "wu.qiang";
    private static final String DEFAULT_ACCOUNT = "zhang.wei";
    private static final String CALLBACK = "/enterprise-api/auth/callback";
    private static final String ACCOUNT = "account";

    private volatile boolean timingOut;

    @Override
    public URI signInPage(String state, String accountHint) {
        String account = accountHint == null || accountHint.isBlank() ? DEFAULT_ACCOUNT : accountHint;
        return UriComponentsBuilder.fromPath(CALLBACK)
                .queryParam("state", state)
                .queryParam(ACCOUNT, account)
                .encode().build().toUri();
    }

    @Override
    public Authentication authenticate(Map<String, String> callbackParameters) {
        String account = callbackParameters.get(ACCOUNT);
        if (timingOut) {
            return new Authentication.Failed(SignInFailure.TIMED_OUT, account);
        }
        if (REFUSED_ACCOUNT.equals(account)) {
            return new Authentication.Failed(SignInFailure.REJECTED, account);
        }
        return Optional.ofNullable(account)
                .flatMap(SamplePeople::find)
                .<Authentication>map(Authentication.Authenticated::new)
                .orElseGet(() -> new Authentication.Failed(SignInFailure.REJECTED, account));
    }

    /** Arranges the stub to answer every sign-in with a timeout (or back to normal). */
    public void timeOutSignIns(boolean timingOut) {
        this.timingOut = timingOut;
    }
}
