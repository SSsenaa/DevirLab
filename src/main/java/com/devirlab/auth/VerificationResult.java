package com.devirlab.auth;

/** Outcome of opening a verification link. */
public enum VerificationResult {
    VERIFIED,
    ALREADY_VERIFIED,
    EXPIRED,
    INVALID
}
