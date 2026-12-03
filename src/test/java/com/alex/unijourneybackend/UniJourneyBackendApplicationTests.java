package com.alex.unijourneybackend;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.context.ApplicationContext;

/**
 * Smoke test against the local stack (Vault, Postgres...): it uses the same "dev" profile as the
 * running app, so Flyway applies new schema migrations after the V1000+ seeds (out of order).
 */
@SpringBootTest(properties = "spring.main.lazy-initialization=true")
@ActiveProfiles("dev")
// GitHub Actions sets CI=true: there is no local stack there (the other tests use Testcontainers)
@DisabledIfEnvironmentVariable(named = "CI", matches = "true", disabledReason = "needs the local stack (Vault, Postgres...)")
class UniJourneyBackendApplicationTests {

	@Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private BeanFactory beanFactory;

	@Test
	void contextLoads() {
		assertNotNull(applicationContext);
		assertNotNull(beanFactory);
    	// altre verifiche di base
	}

}
