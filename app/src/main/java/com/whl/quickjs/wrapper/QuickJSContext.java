package com.whl.quickjs.wrapper;

import java.io.Closeable;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;

/* loaded from: /tmp/mobimusic/apk/classes.dex */
public class QuickJSContext implements Closeable {
    private static final String UNKNOWN_FILE = "unknown.js";
    private final long context;
    private final JSObjectCreator creator;
    private final long currentThreadId;
    private JSObject globalObject;
    private LeakDetectionListener leakDetectionListener;
    private ModuleLoader moduleLoader;
    private final long runtime;
    private boolean destroyed = false;
    private final HashMap<Integer, JSCallFunction> callFunctionMap = new HashMap<>();
    private final List<JSObject> objectRecords = new ArrayList();
    private boolean enableStackTrace = false;

    public static abstract class BytecodeModuleLoader extends ModuleLoader {
        @Override // com.whl.quickjs.wrapper.ModuleLoader
        public String getModuleStringCode(String str) {
            return null;
        }

        @Override // com.whl.quickjs.wrapper.ModuleLoader
        public boolean isBytecodeMode() {
            return true;
        }
    }

    public interface Console {
        void error(String str);

        void info(String str);

        void log(String str);

        void warn(String str);
    }

    public static abstract class DefaultModuleLoader extends ModuleLoader {
        @Override // com.whl.quickjs.wrapper.ModuleLoader
        public byte[] getModuleBytecode(String str) {
            return null;
        }

        @Override // com.whl.quickjs.wrapper.ModuleLoader
        public boolean isBytecodeMode() {
            return false;
        }
    }

    public interface LeakDetectionListener {
        void notifyLeakDetected(JSObject jSObject, String str);
    }

    private QuickJSContext(final JSObjectCreator jSObjectCreator) {
        try {
            this.creator = new JSObjectCreator() { // from class: com.whl.quickjs.wrapper.QuickJSContext.2
                @Override // com.whl.quickjs.wrapper.JSObjectCreator
                public JSArray newArray(QuickJSContext quickJSContext, long j3) {
                    JSArray newArray = jSObjectCreator.newArray(quickJSContext, j3);
                    if (QuickJSContext.this.enableStackTrace) {
                        newArray.setStackTrace(new Throwable());
                    }
                    QuickJSContext.this.objectRecords.add(newArray);
                    return newArray;
                }

                @Override // com.whl.quickjs.wrapper.JSObjectCreator
                public JSFunction newFunction(QuickJSContext quickJSContext, long j3, long j4) {
                    JSFunction newFunction = jSObjectCreator.newFunction(quickJSContext, j3, j4);
                    if (QuickJSContext.this.enableStackTrace) {
                        newFunction.setStackTrace(new Throwable());
                    }
                    QuickJSContext.this.objectRecords.add(newFunction);
                    return newFunction;
                }

                @Override // com.whl.quickjs.wrapper.JSObjectCreator
                public JSObject newObject(QuickJSContext quickJSContext, long j3) {
                    JSObject newObject = jSObjectCreator.newObject(quickJSContext, j3);
                    if (QuickJSContext.this.enableStackTrace) {
                        newObject.setStackTrace(new Throwable());
                    }
                    QuickJSContext.this.objectRecords.add(newObject);
                    return newObject;
                }
            };
            long createRuntime = createRuntime();
            this.runtime = createRuntime;
            this.context = createContext(createRuntime);
            this.currentThreadId = Thread.currentThread().getId();
        } catch (UnsatisfiedLinkError unused) {
            throw new QuickJSException("The so library must be initialized before createContext! QuickJSLoader.init should be called on the Android platform. In the JVM, you need to manually call System.loadLibrary");
        }
    }

    private native Object call(long j3, long j4, long j5, Object[] objArr);

    private void checkDestroyed() {
        if (this.destroyed) {
            throw new QuickJSException("Can not called this after QuickJSContext was destroyed!");
        }
    }

    private void checkSameThread() {
        if (this.currentThreadId != Thread.currentThread().getId()) {
            throw new QuickJSException("Must be call same thread in QuickJSContext.create!");
        }
    }

    private native byte[] compile(long j3, String str, String str2, boolean z);

    public static QuickJSContext create() {
        return new QuickJSContext(new JSObjectCreator() { // from class: com.whl.quickjs.wrapper.QuickJSContext.1
            @Override // com.whl.quickjs.wrapper.JSObjectCreator
            public JSArray newArray(QuickJSContext quickJSContext, long j3) {
                return new QuickJSArray(quickJSContext, j3);
            }

            @Override // com.whl.quickjs.wrapper.JSObjectCreator
            public JSFunction newFunction(QuickJSContext quickJSContext, long j3, long j4) {
                return new QuickJSFunction(quickJSContext, j3, j4);
            }

            @Override // com.whl.quickjs.wrapper.JSObjectCreator
            public JSObject newObject(QuickJSContext quickJSContext, long j3) {
                return new QuickJSObject(quickJSContext, j3);
            }
        });
    }

    public static QuickJSContext create(JSObjectCreator jSObjectCreator) {
        return new QuickJSContext(jSObjectCreator);
    }

    private native long createContext(long j3);

    private native long createRuntime();

    private native void destroyContext(long j3);

    private native void dumpMemoryUsage(long j3, String str);

    private native void dumpObjects(long j3, String str);

    private native void dupValue(long j3, long j4);

    private void dupValue(JSObject jSObject) {
        checkSameThread();
        checkDestroyed();
        dupValue(this.context, jSObject.getPointer());
    }

    private native Object evaluate(long j3, String str, String str2);

    private native Object evaluateModule(long j3, String str, String str2);

    private native Object execute(long j3, byte[] bArr);

    private native void freeDupValue(long j3, long j4);

    private native void freeValue(long j3, long j4);

    private native Object get(long j3, long j4, int i3);

    private native JSObject getGlobalObject(long j3);

    private native long getMemoryUsedSize(long j3);

    private native Object getOwnPropertyNames(long j3, long j4);

    private native Object getProperty(long j3, long j4, String str);

    private native boolean isLiveObject(long j3, long j4);

    private native int length(long j3, long j4);

    private native Object parseJSON(long j3, String str);

    private void putCallFunction(JSCallFunction jSCallFunction) {
        this.callFunctionMap.put(Integer.valueOf(jSCallFunction.hashCode()), jSCallFunction);
    }

    private native void runGC(long j3);

    private native void set(long j3, long j4, Object obj, int i3);

    private native void setMaxStackSize(long j3, int i3);

    private native void setMemoryLimit(long j3, int i3);

    private native void setProperty(long j3, long j4, String str, Object obj);

    private native String stringify(long j3, long j4);

    public Object call(JSObject jSObject, long j3, Object... objArr) {
        checkSameThread();
        checkDestroyed();
        for (Object obj : objArr) {
            if (obj instanceof JSCallFunction) {
                putCallFunction((JSCallFunction) obj);
            }
        }
        return call(this.context, jSObject.getPointer(), j3, objArr);
    }

    public Object callFunctionBack(int i3, Object... objArr) {
        checkSameThread();
        checkDestroyed();
        Object call = this.callFunctionMap.get(Integer.valueOf(i3)).call(objArr);
        if (call instanceof JSCallFunction) {
            putCallFunction((JSCallFunction) call);
        }
        if (call instanceof JSObject) {
            ((JSObject) call).decrementRefCount();
        }
        return call;
    }

    @Override // java.io.Closeable, java.lang.AutoCloseable
    public void close() {
        destroy();
    }

    public byte[] compile(String str) {
        return compile(str, UNKNOWN_FILE);
    }

    public byte[] compile(String str, String str2) {
        if (str == null) {
            throw new NullPointerException("Script cannot be null with " + str2);
        }
        checkSameThread();
        checkDestroyed();
        return compile(this.context, str, str2, false);
    }

    public byte[] compileModule(String str) {
        return compileModule(str, UNKNOWN_FILE);
    }

    public byte[] compileModule(String str, String str2) {
        if (str == null) {
            throw new NullPointerException("Script cannot be null with " + str2);
        }
        checkSameThread();
        checkDestroyed();
        return compile(this.context, str, str2, true);
    }

    public JSArray createNewJSArray() {
        return (JSArray) parseJSON("[]");
    }

    public JSObject createNewJSObject() {
        return parseJSON("{}");
    }

    public void destroy() {
        checkSameThread();
        checkDestroyed();
        this.callFunctionMap.clear();
        releaseObjectRecords();
        this.objectRecords.clear();
        destroyContext(this.context);
        this.destroyed = true;
    }

    public void dumpMemoryUsage() {
        dumpMemoryUsage(this.runtime, null);
    }

    public void dumpMemoryUsage(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        dumpMemoryUsage(this.runtime, file.getAbsolutePath());
    }

    public void dumpObjects() {
        dumpObjects(this.runtime, null);
    }

    public void dumpObjects(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        dumpObjects(this.runtime, file.getAbsolutePath());
    }

    public Object evaluate(String str) {
        return evaluate(str, UNKNOWN_FILE);
    }

    public Object evaluate(String str, String str2) {
        if (str == null) {
            throw new NullPointerException("Script cannot be null with " + str2);
        }
        checkSameThread();
        checkDestroyed();
        return evaluate(this.context, str, str2);
    }

    public Object evaluateModule(String str) {
        return evaluateModule(str, UNKNOWN_FILE);
    }

    public Object evaluateModule(String str, String str2) {
        if (str == null) {
            throw new NullPointerException("Script cannot be null with " + str2);
        }
        checkSameThread();
        checkDestroyed();
        return evaluateModule(this.context, str, str2);
    }

    public Object execute(byte[] bArr) {
        if (bArr == null) {
            throw new NullPointerException("Bytecode cannot be null");
        }
        checkSameThread();
        checkDestroyed();
        return execute(this.context, bArr);
    }

    public void freeValue(JSObject jSObject) {
        checkSameThread();
        checkDestroyed();
        freeValue(this.context, jSObject.getPointer());
        if (jSObject.getRefCount() == 0) {
            this.objectRecords.remove(jSObject);
        }
    }

    public Object get(JSArray jSArray, int i3) {
        checkSameThread();
        checkDestroyed();
        return get(this.context, jSArray.getPointer(), i3);
    }

    public int getCallFunctionMapSize() {
        return this.callFunctionMap.size();
    }

    public JSObjectCreator getCreator() {
        return this.creator;
    }

    public long getCurrentThreadId() {
        return this.currentThreadId;
    }

    public JSObject getGlobalObject() {
        checkSameThread();
        checkDestroyed();
        if (this.globalObject == null) {
            this.globalObject = getGlobalObject(this.context);
        }
        return this.globalObject;
    }

    public long getMemoryUsedSize() {
        return getMemoryUsedSize(this.runtime);
    }

    public ModuleLoader getModuleLoader() {
        return this.moduleLoader;
    }

    public List<JSObject> getObjectRecords() {
        return this.objectRecords;
    }

    public Object getOwnPropertyNames(JSObject jSObject) {
        return getOwnPropertyNames(this.context, jSObject.getPointer());
    }

    public Object getProperty(JSObject jSObject, String str) {
        checkSameThread();
        checkDestroyed();
        return getProperty(this.context, jSObject.getPointer(), str);
    }

    public void hold(JSObject jSObject) {
        checkSameThread();
        checkDestroyed();
        dupValue(jSObject);
    }

    public boolean isLiveObject(JSObject jSObject) {
        return isLiveObject(this.runtime, jSObject.getPointer());
    }

    public int length(JSArray jSArray) {
        checkSameThread();
        checkDestroyed();
        if (isLiveObject(jSArray)) {
            return length(this.context, jSArray.getPointer());
        }
        return 0;
    }

    public Object parse(String str) {
        checkSameThread();
        checkDestroyed();
        return parseJSON(this.context, str);
    }

    @Deprecated
    public JSObject parseJSON(String str) {
        checkSameThread();
        checkDestroyed();
        Object parseJSON = parseJSON(this.context, str);
        if (parseJSON instanceof JSObject) {
            return (JSObject) parseJSON;
        }
        throw new QuickJSException("Only parse json with valid format, must be start with '{', if it contains other case, use parse(String) replace.");
    }

    public void releaseObjectRecords() {
        releaseObjectRecords(true);
    }

    public void releaseObjectRecords(boolean z) {
        JSFunction jSFunction = getGlobalObject().getJSFunction("format");
        Iterator<JSObject> it = this.objectRecords.iterator();
        while (it.hasNext()) {
            JSObject next = it.next();
            if (!next.isRefCountZero() && next != getGlobalObject() && next != jSFunction) {
                int refCount = next.getRefCount();
                if (this.leakDetectionListener != null) {
                    this.leakDetectionListener.notifyLeakDetected(next, (String) jSFunction.call(next));
                }
                if (z) {
                    for (int i3 = 0; i3 < refCount; i3++) {
                        next.decrementRefCount();
                        freeValue(this.context, next.getPointer());
                    }
                    if (next.getRefCount() == 0) {
                        it.remove();
                    }
                }
            }
        }
        jSFunction.release();
    }

    public void removeCallFunction(int i3) {
        this.callFunctionMap.remove(Integer.valueOf(i3));
    }

    public void runGC() {
        runGC(this.runtime);
    }

    public void set(JSArray jSArray, Object obj, int i3) {
        checkSameThread();
        checkDestroyed();
        set(this.context, jSArray.getPointer(), obj, i3);
    }

    public void setConsole(Console console) {
        if (console == null) {
            return;
        }
        JSObject jSObject = getGlobalObject().getJSObject("console");
        jSObject.setProperty("stdout", (JSCallFunction) objArr -> {
            if (objArr != null && objArr.length >= 2 && objArr[0] instanceof String && objArr[1] instanceof String) {
                String level = (String) objArr[0];
                String msg = (String) objArr[1];
                if ("error".equals(level)) console.error(msg);
                else if ("warn".equals(level)) console.warn(msg);
                else if ("info".equals(level)) console.info(msg);
                else console.log(msg);
            }
            return null;
        });
        jSObject.release();
    }

    public void setEnableStackTrace(boolean z) {
        this.enableStackTrace = z;
    }

    public void setLeakDetectionListener(LeakDetectionListener leakDetectionListener) {
        this.leakDetectionListener = leakDetectionListener;
    }

    public void setMaxStackSize(int i3) {
        setMaxStackSize(this.runtime, i3);
    }

    public void setMemoryLimit(int i3) {
        setMemoryLimit(this.runtime, i3);
    }

    public void setModuleLoader(ModuleLoader moduleLoader) {
        checkSameThread();
        checkDestroyed();
        if (moduleLoader == null) {
            throw new NullPointerException("The moduleLoader can not be null!");
        }
        this.moduleLoader = moduleLoader;
    }

    public void setProperty(JSObject jSObject, String str, Object obj) {
        checkSameThread();
        checkDestroyed();
        if (obj instanceof JSCallFunction) {
            putCallFunction((JSCallFunction) obj);
        }
        setProperty(this.context, jSObject.getPointer(), str, obj);
    }

    public String stringify(JSObject jSObject) {
        checkSameThread();
        checkDestroyed();
        return stringify(this.context, jSObject.getPointer());
    }

    public void throwJSException(String str) {
        evaluate("throw \"" + str + "\";");
    }
}
