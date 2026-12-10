package com.mubashir.springbootlearning.exception;

public class InvalidClientCredentialsException extends RuntimeException {
    public InvalidClientCredentialsException() { super("Invalid client credentials"); }
}
