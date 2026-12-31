# -*- coding: utf-8 -*-
"""清风工具箱云端影视源 Python 运行时入口（Chaquopy 调用）。"""
import json
import threading


_LOCK = threading.RLock()
_MODULES = {}
_ACTIVE = {"id": "", "module": None, "spider": None, "error": ""}


def _dump(obj):
    try:
        return json.dumps(obj, ensure_ascii=False, default=str)
    except Exception as exc:
        return json.dumps({"_error": "json_encode_failed: %s" % exc}, ensure_ascii=False)


def load(source_id, script_text):
    """执行云端脚本并实例化 Spider；成功后替换当前活动源。"""
    with _LOCK:
        try:
            mod = _MODULES.get(source_id)
            if mod is None or getattr(mod, "__qf_script_hash__", None) != hash(script_text):
                import uuid
                mod_name = "qf_video_%s_%s" % (
                    "".join(c if c.isalnum() or c == "_" else "_" for c in str(source_id)),
                    uuid.uuid4().hex[:10],
                )
                ns = {"__name__": mod_name, "__file__": "%s.py" % mod_name}
                exec(compile(script_text, "<cloud-video:%s>" % source_id, "exec"), ns, ns)
                ns["__qf_script_hash__"] = hash(script_text)
                mod = ns
                _MODULES[source_id] = mod
            spider_cls = mod.get("Spider") or mod.get("spider")
            if spider_cls is None:
                raise RuntimeError("脚本里没有 Spider 入口")
            spider = spider_cls()
            if hasattr(spider, "init"):
                try:
                    spider.init("{}")
                except Exception:
                    pass
            _ACTIVE.update({"id": str(source_id), "module": mod, "spider": spider, "error": ""})
            name = ""
            try:
                name = str(spider.getName() or "")
            except Exception:
                name = ""
            return _dump({"ok": True, "id": str(source_id), "name": name})
        except Exception as exc:
            import traceback
            _ACTIVE["error"] = str(exc)
            return _dump({"ok": False, "error": str(exc), "trace": traceback.format_exc()[-1200:]})


def _call(method, *args):
    with _LOCK:
        spider = _ACTIVE.get("spider")
        if spider is None:
            return {"_error": "还没有载入云端影视源"}
        fn = getattr(spider, method, None)
        if fn is None:
            return {"_error": "脚本缺少 %s 方法" % method}
        return fn(*args)


def search(keyword, page=1):
    try:
        res = _call("searchContent", str(keyword), False, str(page))
        return _dump(res or {})
    except Exception as exc:
        import traceback
        return _dump({"_error": "%s" % exc, "_trace": traceback.format_exc()[-800:]})


def detail(vod_id):
    try:
        res = _call("detailContent", [str(vod_id)])
        return _dump(res or {})
    except Exception as exc:
        import traceback
        return _dump({"_error": "%s" % exc, "_trace": traceback.format_exc()[-800:]})


def player(flag, play_id):
    try:
        res = _call("playerContent", str(flag or ""), str(play_id or ""), [])
        return _dump(res or {})
    except Exception as exc:
        import traceback
        return _dump({"_error": "%s" % exc, "_trace": traceback.format_exc()[-800:]})


def category(tid, page=1):
    try:
        res = _call("categoryContent", str(tid), str(page), False, "{}")
        return _dump(res or {})
    except Exception as exc:
        return _dump({"_error": "%s" % exc})


def home():
    try:
        res = _call("homeContent", False)
        return _dump(res or {})
    except Exception as exc:
        return _dump({"_error": "%s" % exc})


def clear():
    with _LOCK:
        _ACTIVE.update({"id": "", "module": None, "spider": None, "error": ""})
    return _dump({"ok": True})


def active_id():
    with _LOCK:
        return _dump({"id": _ACTIVE.get("id") or "", "error": _ACTIVE.get("error") or ""})
