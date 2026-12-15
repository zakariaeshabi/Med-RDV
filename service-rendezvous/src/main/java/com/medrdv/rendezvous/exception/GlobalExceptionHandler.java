package com.medrdv.rendezvous.exception;


import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> refus(IllegalArgumentException e) { return ResponseEntity.badRequest().body(e.getMessage()); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<String> conflit(DataIntegrityViolationException e) { return ResponseEntity.status(409).body("Conflit de cle d'idempotence ou de creneau"); }
}
