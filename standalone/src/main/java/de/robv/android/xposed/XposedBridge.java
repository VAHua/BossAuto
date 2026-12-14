package de.robv.android.xposed;

import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Minimal XposedBridge implementation backed by LSPlant.
 * Natives are registered by the Zygisk module before this class is initialized.
 */
public final class XposedBridge {

    private static final String TAG = "BossAutoStandalone";
    private static final Map<Member, HookInfo> HOOKS = new HashMap<>();
    private static final Method CALLBACK;

    static {
        try {
            CALLBACK = HookInfo.class.getMethod("callback", Object[].class);
        } catch (Throwable t) {
            throw new RuntimeException("Failed to initialize XposedBridge", t);
        }
    }

    private static native Method hook0(Object context, Member original, Method callback);

    private static native boolean unhook0(Member target);

    private static native boolean deoptimize0(Member target);

    private static native boolean isHooked0(Member target);

    private static native boolean makeClassInheritable0(Class<?> target);

    private static native Object allocateInstance0(Class<?> clazz);

    private static native boolean invokeConstructor0(
            Object instance, Constructor<?> constructor, Object[] args);

    private static native boolean disableProfileSaver();

    private static native boolean disableHiddenApiRestrictions();

    private XposedBridge() {
    }

    public static void log(String text) {
        Log.i(TAG, text == null ? "null" : text);
    }

    public static void log(Throwable t) {
        Log.e(TAG, "Uncaught Exception", t);
    }

    public static XC_MethodHook.Unhook hookMethod(Member method, XC_MethodHook callback) {
        if (method == null) throw new NullPointerException("method must not be null");
        if (callback == null) throw new NullPointerException("callback must not be null");
        if (Modifier.isAbstract(method.getModifiers())) {
            throw new IllegalArgumentException("Cannot hook abstract method: " + method);
        }
        synchronized (HOOKS) {
            HookInfo info = HOOKS.get(method);
            if (info == null) {
                info = new HookInfo(method);
                Method backup = hook0(info, method, CALLBACK);
                if (backup == null) {
                    throw new IllegalArgumentException("Failed to hook " + method);
                }
                info.backup = backup;
                HOOKS.put(method, info);
            }
            info.callbacks.add(callback);
            return callback.new Unhook(method);
        }
    }

    public static Set<XC_MethodHook.Unhook> hookAllMethods(
            Class<?> clazz, String methodName, XC_MethodHook callback) {
        Set<XC_MethodHook.Unhook> result = new HashSet<>();
        for (Method method : clazz.getDeclaredMethods()) {
            if (method.getName().equals(methodName)) {
                result.add(hookMethod(method, callback));
            }
        }
        return result;
    }

    public static Set<XC_MethodHook.Unhook> hookAllConstructors(
            Class<?> clazz, XC_MethodHook callback) {
        Set<XC_MethodHook.Unhook> result = new HashSet<>();
        for (Constructor<?> constructor : clazz.getDeclaredConstructors()) {
            result.add(hookMethod(constructor, callback));
        }
        return result;
    }

    public static void unhookMethod(Member method, XC_MethodHook callback) {
        synchronized (HOOKS) {
            HookInfo info = HOOKS.get(method);
            if (info == null) return;
            info.callbacks.remove(callback);
            if (info.callbacks.isEmpty()) {
                unhook0(method);
                HOOKS.remove(method);
            }
        }
    }

    public static boolean isHooked(Member method) {
        synchronized (HOOKS) {
            return HOOKS.containsKey(method);
        }
    }

    public static boolean deoptimizeMethod(Member method) {
        return deoptimize0(method);
    }

    public static boolean makeClassInheritable(Class<?> clazz) {
        return makeClassInheritable0(clazz);
    }

    public static Object invokeOriginalMethod(Member method, Object thisObject, Object[] args)
            throws Throwable {
        HookInfo info;
        synchronized (HOOKS) {
            info = HOOKS.get(method);
        }
        if (info == null) throw new IllegalArgumentException("Method is not hooked: " + method);
        return invoke(info.backup, thisObject, args);
    }

    private static Object invoke(Member member, Object thisObject, Object[] args)
            throws Throwable {
        try {
            if (member instanceof Method) {
                Method method = (Method) member;
                method.setAccessible(true);
                return method.invoke(thisObject, args);
            }
            Constructor<?> constructor = (Constructor<?>) member;
            constructor.setAccessible(true);
            return constructor.newInstance(args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    public static final class HookInfo {
        Member backup;
        private final Member method;
        private final boolean isStatic;
        final List<XC_MethodHook> callbacks = new CopyOnWriteArrayList<>();

        public HookInfo(Member method) {
            this.method = method;
            this.isStatic = Modifier.isStatic(method.getModifiers());
        }

        public Object callback(Object[] args) throws Throwable {
            XC_MethodHook.MethodHookParam param = new XC_MethodHook.MethodHookParam();
            param.method = method;

            if (isStatic) {
                param.thisObject = null;
                param.args = args;
            } else {
                param.thisObject = args[0];
                param.args = new Object[args.length - 1];
                System.arraycopy(args, 1, param.args, 0, args.length - 1);
            }

            List<XC_MethodHook> hooks = callbacks;
            int count = hooks.size();
            int beforeIdx = 0;
            do {
                try {
                    hooks.get(beforeIdx).beforeHookedMethod(param);
                } catch (Throwable t) {
                    log(t);
                    param.setResult(null);
                    param.returnEarly = false;
                    continue;
                }
                if (param.returnEarly) {
                    beforeIdx++;
                    break;
                }
            } while (++beforeIdx < count);

            if (!param.returnEarly) {
                try {
                    param.setResult(invoke(backup, param.thisObject, param.args));
                } catch (Throwable t) {
                    param.setThrowable(t);
                }
            }

            int afterIdx = beforeIdx - 1;
            do {
                Object lastResult = param.getResult();
                Throwable lastThrowable = param.getThrowable();
                try {
                    hooks.get(afterIdx).afterHookedMethod(param);
                } catch (Throwable t) {
                    log(t);
                    if (lastThrowable == null) {
                        param.setResult(lastResult);
                    } else {
                        param.setThrowable(lastThrowable);
                    }
                }
            } while (--afterIdx >= 0);

            return param.getResultOrThrowable();
        }
    }
}
