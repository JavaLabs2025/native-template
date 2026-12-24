package org.example;

public class Main {
    public interface Example {
        double calculate(int a, double b, float c);
    }

    public static void main(String[] args) {
        Example example = Native.load(System.getProperty("example.library"), Example.class);
        System.out.println("calculate(2, 3.5, 4.0f) = " + example.calculate(2, 3.5, 4.0f));
    }
}
