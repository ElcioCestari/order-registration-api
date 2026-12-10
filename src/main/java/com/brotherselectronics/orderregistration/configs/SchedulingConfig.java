package com.brotherselectronics.orderregistration.configs;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Runs the reconciliation routines (step 15). Off when {@code app.scheduling.enabled=false}: the tests turn it off
 * and call each routine directly, so nothing changes their data behind their back.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
