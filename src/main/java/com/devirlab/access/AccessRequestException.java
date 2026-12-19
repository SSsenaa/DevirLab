package com.devirlab.access;

/** US-21: an access request that breaks one of the request rules; the message is shown to the user. */
public class AccessRequestException extends RuntimeException {

    public AccessRequestException(String message) {
        super(message);
    }
}
