package com.brotherselectronics.orderregistration.configs;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

/** Hands the SDK to the Logback appender of logback-spring.xml, which Spring does not manage. */
@Component
public class OpenTelemetryConfig implements InitializingBean {
    private final OpenTelemetry openTelemetry;

    public OpenTelemetryConfig(OpenTelemetry openTelemetry) {
        this.openTelemetry = openTelemetry;
    }

    @Override
    public void afterPropertiesSet() {
        OpenTelemetryAppender.install(this.openTelemetry);
    }
}
