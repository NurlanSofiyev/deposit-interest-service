package org.ikigaidigital.bootstrap;

import org.ikigaidigital.TimeDepositCalculator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the framework-free domain into Spring.
 */
@Configuration(proxyBeanMethods = false)
class ApplicationConfiguration {

    @Bean
    TimeDepositCalculator timeDepositCalculator() {
        return new TimeDepositCalculator();
    }

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
