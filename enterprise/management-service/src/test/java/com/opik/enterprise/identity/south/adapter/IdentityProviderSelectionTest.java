package com.opik.enterprise.identity.south.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.opik.enterprise.identity.south.port.IdentityProviderPort;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** EN-02 AC-2: the identity provider is chosen by deployment configuration and a missing one fails at startup. */
class IdentityProviderSelectionTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(IdentityProviderConfiguration.class);

    @Test
    void refusesToStartWhenUassIsSelectedButNotImplemented() {
        contextRunner.withPropertyValues("enterprise.identity.provider=uass")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .hasMessageContaining("uass")
                            .hasMessageContaining("not implemented");
                });
    }

    @Test
    void refusesToStartWhenOidcIsSelectedWithoutItsSettings() {
        contextRunner.withPropertyValues("enterprise.identity.provider=oidc")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .hasMessageContaining("oidc")
                            .hasMessageContaining("client-id");
                });
    }

    @Test
    void startsWithTheStubWhenItIsSelected() {
        contextRunner.withPropertyValues("enterprise.identity.provider=stub")
                .run(context -> assertThat(context).hasNotFailed().hasSingleBean(IdentityProviderPort.class));
    }
}
