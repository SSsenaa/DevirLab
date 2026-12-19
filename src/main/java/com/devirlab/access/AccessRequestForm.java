package com.devirlab.access;

import jakarta.validation.constraints.Size;

/** US-21: the request form; the message is optional. */
public class AccessRequestForm {

    @Size(max = AccessRequestService.MAX_MESSAGE_LENGTH,
            message = "İstek mesajı en fazla " + AccessRequestService.MAX_MESSAGE_LENGTH + " karakter olabilir.")
    private String requestMessage;

    public String getRequestMessage() {
        return requestMessage;
    }

    public void setRequestMessage(String requestMessage) {
        this.requestMessage = requestMessage;
    }
}
