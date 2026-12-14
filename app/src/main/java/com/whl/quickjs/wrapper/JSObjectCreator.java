package com.whl.quickjs.wrapper;

/* loaded from: /tmp/mobimusic/apk/classes.dex */
public interface JSObjectCreator {
    JSArray newArray(QuickJSContext quickJSContext, long j3);

    JSFunction newFunction(QuickJSContext quickJSContext, long j3, long j4);

    JSObject newObject(QuickJSContext quickJSContext, long j3);
}
