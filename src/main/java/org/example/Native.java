package org.example;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public final class Native {
    private Native (){}

    public static <T> T load(String libraryName, Class<T> iface){
        if (!iface.isInterface()) {
            throw new IllegalArgumentException("Expected interface, got: " + iface.getName());
        }
        //global - плюс доступна всем потокам, минус память не возращается.
        //auto - плюс доступна всем потокам, управляется gc
        //confined - полное управление разрабом, принадлежит потоку, который вызвал, сами закрываем
        //shared - полное управление разрабом, но доступна между потоками, нужно закрывать но плюс закрываем из любого треда
        Arena arena = Arena.ofAuto(); // GC освободит, когда прокси станет недостижим
        SymbolLookup lookup = SymbolLookup.libraryLookup(libraryName, arena);

        Map<Method, MethodHandle> handles = new HashMap<>();
        for (Method m : iface.getMethods()) {
            if (Modifier.isStatic(m.getModifiers()) || m.isDefault()) {
                continue;
            }
            String nativeName = resolveName(m);
            MemorySegment symbol = lookup.find(nativeName)
                    .orElseThrow(() -> new NativeSymbolNotFoundException(nativeName));
            FunctionDescriptor desc = descriptorOf(m);     // по типам параметров/результата
            /*
            * Linker — это интерфейс из java.lang.foreign, представляющий ABI платформы (Application Binary Interface). Linker.nativeLinker() возвращает линкер для нативной платформы, на которой запущена JVM:
            на Linux x86-64 — System V AMD64 ABI,
            на macOS x86-64/arm64 — Mach-O ABI,
            на Windows x86-64 — Microsoft x64 ABI.
            * */
            MethodHandle mh = Linker.nativeLinker().downcallHandle(symbol, desc);
            handles.put(m, mh);
        }
        var handler = new NativeInvocationHandler(handles, arena);
        //Proxy в рантайм создает класс(интерфейс)
        return iface.cast(Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                handler
        ));
    }

    private static String resolveName(Method m) {
        NativeName ann = m.getAnnotation(NativeName.class);
        if (ann != null) {
            String name = ann.value();
            if (name == null || name.isEmpty()) {
                throw new IllegalArgumentException(
                        "@NativeName on " + m + " must have a non-empty value");
            }
            return name;
        }
        return m.getName();
    }
    private static FunctionDescriptor descriptorOf(Method m) {
        Class<?> ret = m.getReturnType();
        Class<?>[] params = m.getParameterTypes();

        for (Class<?> p : params) {
            if (p == void.class) {
                throw new UnsupportedTypeException(
                        "void is not allowed as a parameter type (method: " + m + ")");
            }
        }

        MemoryLayout[] argLayouts = new MemoryLayout[params.length];
        for (int i = 0; i < params.length; i++) {
            argLayouts[i] = toLayout(params[i], m);
        }

        if (ret == void.class) {
            return FunctionDescriptor.ofVoid(argLayouts);
        }
        return FunctionDescriptor.of(toLayout(ret, m), argLayouts);
    }

    private static MemoryLayout toLayout(Class<?> type, Method context) {
        if (type == int.class)    return ValueLayout.JAVA_INT;
        if (type == long.class)   return ValueLayout.JAVA_LONG;
        if (type == float.class)  return ValueLayout.JAVA_FLOAT;
        if (type == double.class) return ValueLayout.JAVA_DOUBLE;
        if (type == String.class) return ValueLayout.ADDRESS; // доп. задание
        throw new UnsupportedTypeException(
                "Unsupported type: " + type.getName() + " (method: " + context + ")");
    }
}
