package com.cts.payment.stripe;

import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import org.springframework.stereotype.Component;

@Component
public class StripeSessionFetcherImpl implements StripeSessionFetcher {

    @Override
    public Session fetch(String sessionId) throws StripeException {
        return Session.retrieve(sessionId);
    }
}
