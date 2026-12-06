package com.paysplit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** The whole application starts with the test profile (H2 + sandbox providers) and Flyway migrations apply. */
@SpringBootTest
@ActiveProfiles("test")
class PaysplitApplicationTests {

	@Test
	void contextLoads() {
	}

}
