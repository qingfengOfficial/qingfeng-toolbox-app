package com.whl.quickjs.wrapper;

/* loaded from: /tmp/mobimusic/apk/classes.dex */
public interface JSFunction extends JSObject {
    Object call(Object... objArr);

    void callVoid(Object... objArr);
}
