package de.robv.android.xposed;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal XposedHelpers implementation for the standalone Zygisk payload.
 * Only the subset used by BOSS Auto is implemented.
 */
@SuppressWarnings({"unused", "WeakerAccess"})
public final class XposedHelpers {

    private XposedHelpers() {
    }

    public static Class<?> findClass(String className, ClassLoader classLoader) {
        try {
            return Class.forName(className, false, classLoader);
        } catch (ClassNotFoundException e) {
            throw new NoClassDefFoundError(className);
        }
    }

    public static XC_MethodHook.Unhook findAndHookMethod(
            Class<?> clazz, String methodName, Object... parameterTypesAndCallback) {
        if (parameterTypesAndCallback.length == 0
                || !(parameterTypesAndCallback[parameterTypesAndCallback.length - 1] instanceof XC_MethodHook)) {
            throw new IllegalArgumentException("no callback passed to findAndHookMethod");
        }
        XC_MethodHook callback =
                (XC_MethodHook) parameterTypesAndCallback[parameterTypesAndCallback.length - 1];
        Class<?>[] parameterTypes = new Class<?>[parameterTypesAndCallback.length - 1];
        for (int i = 0; i < parameterTypes.length; i++) {
            parameterTypes[i] = (Class<?>) parameterTypesAndCallback[i];
        }
        try {
            Method method = clazz.getDeclaredMethod(methodName, parameterTypes);
            method.setAccessible(true);
            return XposedBridge.hookMethod(method, callback);
        } catch (NoSuchMethodException e) {
            throw new NoSuchMethodError(clazz.getName() + "#" + methodName);
        }
    }

    public static Object callMethod(Object obj, String methodName, Object... args) {
        Class<?> clazz;
        Object target;
        if (obj instanceof Class<?>) {
            clazz = (Class<?>) obj;
            target = null;
        } else {
            clazz = obj.getClass();
            target = obj;
        }
        Method method = findMethod(clazz, methodName, args);
        if (method == null) {
            throw new NoSuchMethodError(clazz.getName() + "#" + methodName + "/" + args.length);
        }
        try {
            method.setAccessible(true);
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw new RuntimeException(e.getCause());
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static Object newInstance(Class<?> clazz, Object... args) {
        for (Constructor<?> constructor : clazz.getDeclaredConstructors()) {
            if (constructor.getParameterCount() != args.length) continue;
            if (!isAssignable(constructor.getParameterTypes(), args)) continue;
            try {
                constructor.setAccessible(true);
                return constructor.newInstance(args);
            } catch (InvocationTargetException e) {
                throw new RuntimeException(e.getCause());
            } catch (Throwable t) {
                throw new RuntimeException(t);
            }
        }
        throw new NoSuchMethodError(clazz.getName() + ".<init>/" + args.length);
    }

    public static Object getObjectField(Object obj, String fieldName) {
        try {
            Field field = findField(obj.getClass(), fieldName);
            field.setAccessible(true);
            return field.get(obj);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static void setObjectField(Object obj, String fieldName, Object value) {
        try {
            Field field = findField(obj.getClass(), fieldName);
            field.setAccessible(true);
            field.set(obj, value);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static int getIntField(Object obj, String fieldName) {
        try {
            Field field = findField(obj.getClass(), fieldName);
            field.setAccessible(true);
            return field.getInt(obj);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static void setIntField(Object obj, String fieldName, int value) {
        try {
            Field field = findField(obj.getClass(), fieldName);
            field.setAccessible(true);
            field.setInt(obj, value);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static boolean getBooleanField(Object obj, String fieldName) {
        try {
            Field field = findField(obj.getClass(), fieldName);
            field.setAccessible(true);
            return field.getBoolean(obj);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static void setBooleanField(Object obj, String fieldName, boolean value) {
        try {
            Field field = findField(obj.getClass(), fieldName);
            field.setAccessible(true);
            field.setBoolean(obj, value);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static Method findMethodExact(Class<?> clazz, String methodName, Class<?>... parameterTypes) {
        try {
            Method method = clazz.getDeclaredMethod(methodName, parameterTypes);
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException e) {
            throw new NoSuchMethodError(clazz.getName() + "#" + methodName);
        }
    }

    public static Field findField(Class<?> clazz, String fieldName) {
        for (Class<?> c = clazz; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(fieldName);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldError(clazz.getName() + "#" + fieldName);
    }

    private static Method findMethod(Class<?> clazz, String name, Object[] args) {
        List<Class<?>> hierarchy = new ArrayList<>();
        for (Class<?> c = clazz; c != null; c = c.getSuperclass()) {
            hierarchy.add(c);
        }
        for (Class<?> c : hierarchy) {
            for (Method method : c.getDeclaredMethods()) {
                if (!method.getName().equals(name)) continue;
                if (method.getParameterCount() != args.length) continue;
                if (!isAssignable(method.getParameterTypes(), args)) continue;
                return method;
            }
        }
        for (Method method : clazz.getMethods()) {
            if (!method.getName().equals(name)) continue;
            if (method.getParameterCount() != args.length) continue;
            if (!isAssignable(method.getParameterTypes(), args)) continue;
            return method;
        }
        return null;
    }

    private static boolean isAssignable(Class<?>[] parameterTypes, Object[] args) {
        for (int i = 0; i < parameterTypes.length; i++) {
            Class<?> parameterType = parameterTypes[i];
            Object arg = args[i];
            if (parameterType.isPrimitive()) {
                if (arg == null) return false;
                Class<?> boxed = box(parameterType);
                if (!boxed.isInstance(arg)) return false;
            } else if (arg != null && !parameterType.isInstance(arg)) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> box(Class<?> primitive) {
        if (primitive == boolean.class) return Boolean.class;
        if (primitive == byte.class) return Byte.class;
        if (primitive == char.class) return Character.class;
        if (primitive == short.class) return Short.class;
        if (primitive == int.class) return Integer.class;
        if (primitive == long.class) return Long.class;
        if (primitive == float.class) return Float.class;
        if (primitive == double.class) return Double.class;
        if (primitive == void.class) return Void.class;
        return primitive;
    }
}
