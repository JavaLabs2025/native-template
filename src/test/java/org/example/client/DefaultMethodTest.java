package org.example.client;

import org.example.Native;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DefaultMethodTest {
    interface Example {
        float half(float value);

        default float quarter(float value) {
            return half(half(value));
        }
    }

    @Test
    void invokesDefaultMethodOnNonPublicInterfaceFromAnotherPackage() {
        Example example = Native.load(System.getProperty("example.library"), Example.class);
        assertEquals(2.0f, example.quarter(8.0f));
    }
}
