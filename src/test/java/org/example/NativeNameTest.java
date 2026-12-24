package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NativeNameTest {

    // 1. Методы с @NativeName: Java-имя отличается от C-символа
    public interface StandardLibrary {
        @NativeName("getpid")
        int getProcessId();

        @NativeName("abs")
        int absoluteValue(int value);
    }

    // 2. Метод без аннотации: Java-имя совпадает с C-символом
    public interface ExampleLibrary {
        double calculate(int a, double b, float c);
        long identity64(long value);
    }

    // 3. Смешанный интерфейс: часть методов с аннотацией, часть без
    public interface MixedLibrary {
        @NativeName("calculate")
        double compute(int a, double b, float c);

        long identity64(long value); // без аннотации, имя совпадает
    }

    @Test
    void nativeNameRenamesMethod() {
        StandardLibrary libc = Native.load("libc.so.6", StandardLibrary.class);

        int pid = libc.getProcessId();
        assertTrue(pid > 0, "getpid() should return positive PID, got: " + pid);

        assertEquals(42, libc.absoluteValue(-42));
        assertEquals(0, libc.absoluteValue(0));
        assertEquals(7, libc.absoluteValue(7));
    }

    @Test
    void methodWithoutAnnotationBindsByName() {
        ExampleLibrary lib = Native.load(
                System.getProperty("example.library"), ExampleLibrary.class);

        assertEquals(16.0, lib.calculate(2, 3.5, 4.0f), 1e-9);
        assertEquals(5_000_000_000L, lib.identity64(5_000_000_000L));
    }

    @Test
    void annotationAndNoAnnotationCanBeMixed() {
        MixedLibrary lib = Native.load(
                System.getProperty("example.library"), MixedLibrary.class);

        assertEquals(16.0, lib.compute(2, 3.5, 4.0f), 1e-9);
        assertEquals(5_000_000_000L, lib.identity64(5_000_000_000L));
    }

    @Test
    void repeatedCallsThroughNativeNameWork() {
        StandardLibrary libc = Native.load("libc.so.6", StandardLibrary.class);

        int first = libc.getProcessId();
        int second = libc.getProcessId();
        assertEquals(first, second, "Repeated getpid() calls should return same PID");
    }
}