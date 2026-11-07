package com.conciliayc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BackendSmokeTest {

    @Test
    void debeUtilizarJava21() {
        assertEquals(21, Runtime.version().feature());
    }
}