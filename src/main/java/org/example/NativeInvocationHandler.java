package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.util.Map;

public class NativeInvocationHandler implements InvocationHandler {
    private final Map<Method, MethodHandle> handles;
    private final Arena loadArena;

    public NativeInvocationHandler(Map<Method, MethodHandle> handles, Arena loadArena) {
        this.handles = handles;
        this.loadArena = loadArena;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        // Object-методы (toString/hashCode/equals) обрабатываем отдельно
        if (method.getDeclaringClass() == Object.class) {
            return handleObjectMethod(proxy, method, args);
        }
        MethodHandle mh = handles.get(method);
        if (mh == null) throw new NativeSymbolNotFoundException(method.getName());

        try (Arena callArena = Arena.ofConfined()) {
            Object[] converted = convertArgs(args, callArena);
            return mh.invokeWithArguments(converted);
        }
    }

    private Object handleObjectMethod(Object proxy, Method method, Object[] args) {
        return switch (method.getName()) {
            case "toString" -> "NativeProxy[" + proxy.getClass().getInterfaces()[0].getName() + "]";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> args != null && args.length == 1 && proxy == args[0];
            default -> throw new UnsupportedOperationException("Unexpected Object method: " + method);
        };
    }

    private Object[] convertArgs(Object[] args, Arena callArena) {
        if (args == null || args.length == 0) {
            return args;
        }
        Object[] converted = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (arg instanceof String s) {
                converted[i] = toCString(callArena, s);
            } else {
                converted[i] = arg; // примитивы и MemorySegment
            }
        }
        return converted;
    }

    private MemorySegment toCString(Arena callArena, String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == 0 || c > 0x7F) {
                throw new IllegalArgumentException(
                        "Only ASCII strings without NUL are supported, got: " + s);
            }
        }
        return callArena.allocateFrom(s);
    }
}

