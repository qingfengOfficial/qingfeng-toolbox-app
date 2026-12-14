package com.whl.quickjs.wrapper;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;

/* loaded from: /tmp/mobimusic/apk/classes.dex */
public class QuickJSObject implements JSObject {
    private final QuickJSContext context;
    private final long pointer;
    private int refCount;
    private Throwable stackTrace;

    public QuickJSObject(QuickJSContext quickJSContext, long j3) {
        this.context = quickJSContext;
        this.pointer = j3;
        this.refCount++;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static /* synthetic */ Object lambda$setProperty$0(Method method, Object obj, Object[] objArr) {
        try {
            return method.invoke(obj, objArr);
        } catch (IllegalAccessException e4) {
            e4.printStackTrace();
            return null;
        } catch (InvocationTargetException e5) {
            e5.printStackTrace();
            return null;
        }
    }

    private void setPropertyObject(String str, Object obj) {
        checkRefCountIsZero();
        this.context.setProperty(this, str, obj);
    }

    public final void checkRefCountIsZero() {
        if (isRefCountZero()) {
            throw new QuickJSException("The call threw an exception, the reference count of the current object has already reached zero.");
        }
    }

    public void convertToMap(Object obj, Object obj2, HashSet<Long> hashSet, MapFilter mapFilter, Object obj3) {
        String str;
        Object obj4;
        Object property;
        HashSet<Long> hashSet2 = hashSet;
        MapFilter mapFilter2 = mapFilter;
        JSObject jSObject = (JSObject) obj;
        long pointer = jSObject.getPointer();
        if (hashSet2.contains(Long.valueOf(pointer))) {
            return;
        }
        hashSet2.add(Long.valueOf(pointer));
        boolean z = obj instanceof JSArray;
        JSArray names = z ? (JSArray) obj : jSObject.getNames();
        int length = names.length();
        int i3 = 0;
        while (i3 < length) {
            if (z) {
                property = names.get(i3);
                str = null;
                obj4 = obj3;
            } else {
                str = (String) names.get(i3);
                obj4 = obj3;
                if (mapFilter2 == null || !mapFilter2.shouldSkipKey(str, pointer, obj4)) {
                    property = jSObject.getProperty(str);
                } else {
                    i3++;
                    hashSet2 = hashSet;
                    mapFilter2 = mapFilter;
                    continue;
                }
            }
            String str2 = str;
            Object obj5 = property;
            if (obj5 instanceof JSFunction) {
                ((JSFunction) obj5).release();
            } else if (obj5 instanceof JSArray) {
                JSArray jSArray = (JSArray) obj5;
                ArrayList arrayList = new ArrayList(jSArray.length());
                convertToMap(obj5, arrayList, hashSet2, mapFilter2, obj4);
                if (!arrayList.isEmpty()) {
                    if (obj2 instanceof HashMap) {
                        ((HashMap) obj2).put(str2, arrayList);
                    } else if (obj2 instanceof ArrayList) {
                        ((ArrayList) obj2).add(arrayList);
                    }
                }
                jSArray.release();
            } else if (obj5 instanceof JSObject) {
                HashMap hashMap = new HashMap();
                convertToMap(obj5, hashMap, hashSet, mapFilter, obj3);
                if (!hashMap.isEmpty()) {
                    if (obj2 instanceof HashMap) {
                        ((HashMap) obj2).put(str2, hashMap);
                    } else if (obj2 instanceof ArrayList) {
                        ((ArrayList) obj2).add(hashMap);
                    }
                }
                ((JSObject) obj5).release();
            } else if (obj2 instanceof HashMap) {
                ((HashMap) obj2).put(str2, obj5);
            } else if (obj2 instanceof ArrayList) {
                ((ArrayList) obj2).add(obj5);
            }
            i3++;
            hashSet2 = hashSet;
            mapFilter2 = mapFilter;
        }
        if (z) {
            return;
        }
        names.release();
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void decrementRefCount() {
        checkRefCountIsZero();
        this.refCount--;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public Boolean getBoolean(String str) {
        Object property = getProperty(str);
        if (property instanceof Boolean) {
            return (Boolean) property;
        }
        return null;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public Boolean getBooleanProperty(String str) {
        return getBoolean(str);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public byte[] getBytes(String str) {
        Object property = getProperty(str);
        if (property instanceof byte[]) {
            return (byte[]) property;
        }
        return null;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public QuickJSContext getContext() {
        return this.context;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public Double getDouble(String str) {
        Object property = getProperty(str);
        if (property instanceof Double) {
            return (Double) property;
        }
        return null;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public Double getDoubleProperty(String str) {
        return getDouble(str);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public Integer getIntProperty(String str) {
        return getInteger(str);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public Integer getInteger(String str) {
        Object property = getProperty(str);
        if (property instanceof Integer) {
            return (Integer) property;
        }
        return null;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public JSArray getJSArray(String str) {
        Object property = getProperty(str);
        if (property instanceof JSArray) {
            return (JSArray) property;
        }
        return null;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public JSArray getJSArrayProperty(String str) {
        return getJSArray(str);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public JSFunction getJSFunction(String str) {
        Object property = getProperty(str);
        if (property instanceof JSFunction) {
            return (JSFunction) property;
        }
        return null;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public JSFunction getJSFunctionProperty(String str) {
        return getJSFunction(str);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public JSObject getJSObject(String str) {
        Object property = getProperty(str);
        if (property instanceof JSObject) {
            return (JSObject) property;
        }
        return null;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public JSObject getJSObjectProperty(String str) {
        return getJSObject(str);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public Long getLong(String str) {
        Object property = getProperty(str);
        if (property instanceof Long) {
            return (Long) property;
        }
        return null;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public JSArray getNames() {
        checkRefCountIsZero();
        return (JSArray) this.context.getOwnPropertyNames(this);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public JSArray getOwnPropertyNames() {
        return getNames();
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public long getPointer() {
        return this.pointer;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public Object getProperty(String str) {
        checkRefCountIsZero();
        return this.context.getProperty(this, str);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public int getRefCount() {
        return this.refCount;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public Throwable getStackTrace() {
        return this.stackTrace;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public String getString(String str) {
        Object property = getProperty(str);
        if (property instanceof String) {
            return (String) property;
        }
        return null;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public String getStringProperty(String str) {
        return getString(str);
    }

    public int hashCode() {
        return Arrays.hashCode(new long[]{this.pointer});
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void hold() {
        checkRefCountIsZero();
        this.refCount++;
        this.context.hold(this);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public boolean isAlive() {
        return !isRefCountZero();
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public boolean isRefCountZero() {
        return this.refCount == 0;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void release() {
        if (isRefCountZero()) {
            return;
        }
        this.refCount--;
        this.context.freeValue(this);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setProperty(String str, double d4) {
        setPropertyObject(str, Double.valueOf(d4));
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setProperty(String str, int i3) {
        setPropertyObject(str, Integer.valueOf(i3));
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setProperty(String str, long j3) {
        setPropertyObject(str, Long.valueOf(j3));
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setProperty(String str, JSCallFunction jSCallFunction) {
        setPropertyObject(str, jSCallFunction);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setProperty(String str, JSObject jSObject) {
        setPropertyObject(str, jSObject);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setProperty(String str, Class<?> cls) {
        // 简化实现：不再支持反射注入 Java 类实例（本项目未使用此能力，避免依赖反编译不全的内部类）
        if (cls == null) {
            throw new NullPointerException("The JavaObj cannot be null");
        }
        throw new IllegalArgumentException("setProperty(Class) is not supported in this build");
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setProperty(String str, String str2) {
        setPropertyObject(str, str2);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setProperty(String str, boolean z) {
        setPropertyObject(str, Boolean.valueOf(z));
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setProperty(String str, byte[] bArr) {
        setPropertyObject(str, bArr);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public void setStackTrace(Throwable th) {
        this.stackTrace = th;
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public String stringify() {
        checkRefCountIsZero();
        return this.context.stringify(this);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public ArrayList<Object> toArray() {
        return toArray(null);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public ArrayList<Object> toArray(MapFilter mapFilter) {
        return toArray(mapFilter, null);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public ArrayList<Object> toArray(MapFilter mapFilter, Object obj) {
        throw new UnsupportedOperationException("Object types are not yet supported for conversion to array. You should use toMap.");
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public HashMap<String, Object> toMap() {
        return toMap(null);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public HashMap<String, Object> toMap(MapFilter mapFilter) {
        return toMap(mapFilter, null);
    }

    @Override // com.whl.quickjs.wrapper.JSObject
    public HashMap<String, Object> toMap(MapFilter mapFilter, Object obj) {
        HashMap<String, Object> hashMap = new HashMap<>();
        HashSet<Long> hashSet = new HashSet<>();
        convertToMap(this, hashMap, hashSet, mapFilter, obj);
        hashSet.clear();
        return hashMap;
    }

    public String toString() {
        checkRefCountIsZero();
        JSFunction jSFunction = getJSFunction("toString");
        String str = (String) jSFunction.call(new Object[0]);
        jSFunction.release();
        return str;
    }
}
