package org.example;

public class Main {
    interface ExampleLibrary {
        double calculate(int a, double b, float c);

        @NativeName("identity64")
        long identity(long value);
    }

    public static void main(String[] args) {
        String path = System.getProperty("example.library");
        System.out.println("Тестовая библиотека: " + path);
        var library = Native.load(path, ExampleLibrary.class);
        System.out.println("calculate(2, 3.5, 4.0f) = " + library.calculate(2, 3.5, 4.0f));
        System.out.println("identity(5000000000) = " + library.identity(5_000_000_000L));
    }
}
