package com.krikbuzz.krikbuzz.exception;

public class DuplicateEmailException extends RuntimeException{

    public DuplicateEmailException(){
        super("Email already registered");
    }

}
