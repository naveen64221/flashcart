package com.naveen.flashcart.order;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Thrown when there is not enough stock. Spring turns it into HTTP 409 Conflict. */
public class SoldOutException extends ResponseStatusException {
    public SoldOutException() {
        super(HttpStatus.CONFLICT, "Sold out");
    }
}
