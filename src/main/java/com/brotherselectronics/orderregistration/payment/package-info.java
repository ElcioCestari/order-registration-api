/**
 * Payment: charges an order through a {@link com.brotherselectronics.orderregistration.payment.gateway.PaymentGateway}
 * (a simulator, no real gateway) and keeps the result. Finds the customer through identity and finishes the order
 * through ordering, using their public APIs only.
 */
@ApplicationModule(allowedDependencies = {"identity", "ordering", "shared :: exceptions"})
package com.brotherselectronics.orderregistration.payment;

import org.springframework.modulith.ApplicationModule;
