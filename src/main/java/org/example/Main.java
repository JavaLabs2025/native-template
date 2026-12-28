package org.example;

public class Main {

    interface Example {
        double calculate(int a, double b, float c);

        @NativeName("ascii_length")
        long length(String text);
    }

    public static void main(String[] args) {

        String path = System.getProperty("example.library");
        Example library = Native.load(path, Example.class);
        System.out.println("calculate(2, 3.5, 4.0f) = " + library.calculate(2, 3.5, 4.0f));
        System.out.println("ascii_length(\"Hello\") = " + library.length("Hello"));
    }
}
