package com.brotherselectronics.orderregistration;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Fails when a module reaches into another module's internals or the modules depend on each other in a cycle.
 */
class ModularityTest {

    static final ApplicationModules modules = ApplicationModules.of(OrderRegistrationApplication.class);

    @Test
    void verifiesModularStructure() {
        modules.verify();
    }
}
