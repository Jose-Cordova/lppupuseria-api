package com.devjose.lppupuseria_api.exceptions;

import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void conflictoDeConcurrenciaOptimistaSeTraduceEn409ProblemDetail() {
        ResponseEntity<ProblemDetail> respuesta = handler.handleOptimisticLock(
                new OptimisticLockingFailureException("version desactualizada"));

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        ProblemDetail body = respuesta.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getStatus()).isEqualTo(409);
        assertThat(body.getTitle()).isEqualTo("Conflicto de concurrencia");
        assertThat(body.getDetail()).contains("modificado por otra operación");
    }
}
