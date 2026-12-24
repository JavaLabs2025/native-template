package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.nio.file.Path;

import static java.lang.foreign.ValueLayout.*;

public class Main {

    public interface ExampleLibrary {
        double calculate(int a, double b, float c);
        long identity64(long value);
        float half(float value);
        void store_value(int value);
        int read_value();
        long ascii_length(String text);
    }

    public static void main(String[] args) {
        String libraryPath = System.getProperty("example.library");
        System.out.println("Тестовая библиотека: " + libraryPath);

        ExampleLibrary lib = Native.load(libraryPath, ExampleLibrary.class);

        System.out.println("calculate(2, 3.5, 4.0f) = " + lib.calculate(2, 3.5, 4.0f));
        System.out.println("identity64(5_000_000_000L) = " + lib.identity64(5_000_000_000L));
        System.out.println("half(-2.5f) = " + lib.half(-2.5f));

        lib.store_value(42);
        System.out.println("read_value() = " + lib.read_value());

        System.out.println("ascii_length(\"Hello\") = " + lib.ascii_length("Hello"));
        System.out.println("ascii_length(\"\") = " + lib.ascii_length(""));
    }
}
