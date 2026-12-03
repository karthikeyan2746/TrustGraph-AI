package com.trustgraph.service;

import com.trustgraph.entity.User;

/** Delivery channel for step-up codes. Production must provide an SMS/email/push implementation. */
public interface OtpDelivery {
    void deliver(User user, String txReference, String otp);
}
