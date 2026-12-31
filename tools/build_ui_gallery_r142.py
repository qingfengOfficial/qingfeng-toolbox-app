#!/usr/bin/env python3
"""Build the R142 UI screenshot gallery and change list.

Inputs:
  - src/app/src/screenshotTestDebug/reference/**/*.png (current layoutlib renders)
  - backups/r142-ui-shots/before.sha256 (pre-R142 reference baseline hashes)
  - build_r142_shots_all2.log (last full --tests update run; FAILED previews)
  - src/app/src/screenshotTest/kotlin/.../preview/*.kt (preview function metadata)

Outputs:
  - backups/r142-ui-shots/change-list.tsv
  - 界面设计图-v2.6-R142/assets/*.webp
  - 界面设计图-v2.6-R142/index.html (single-file gallery, embedded data URIs)
  - 界面设计图-v2.6-R142/索引.txt
  - 界面设计图-v2.6-R142-变化截图.zip (full-res original PNGs of changed previews)
"""
from __future__ import annotations

import base64
import hashlib
import html
import io
import os
import re
import zipfile
from collections import Counter, defaultdict
from pathlib import Path

from PIL import Image

ROOT = Path("/home/user/Doubao/chats/38458298403296514")
REF_ROOT = ROOT / "src/app/src/screenshotTestDebug/reference"
BEFORE = ROOT / "backups/r142-ui-shots/before.sha256"
FAIL_LOG = ROOT / "build_r142_shots_all2.log"
PREVIEW_DIR = ROOT / "src/app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview"
OUT_DIR = ROOT / "界面设计图-v2.6-R142"
CHANGE_TSV = ROOT / "backups/r142-ui-shots/change-list.tsv"
CHANGE_ZIP = ROOT / "界面设计图-v2.6-R142-变化截图.zip"

STATUS_LABEL = {
    "changed": "本轮变化",
    "same": "与基线一致",
    "failed_kept": "渲染失败·沿用旧图",
    "failed_no_image": "渲染失败·无新图",
}


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def parse_previews():
    previews = []
    pat = re.compile(
        r'@PreviewTest\s*\n@Preview\(name\s*=\s*"([^"]+)"[^\n]*\)\s*\n@Composable\s*\nfun (\w+)\(',
        re.S,
    )
    for kt in sorted(PREVIEW_DIR.glob("*.kt")):
        src = kt.read_text(encoding="utf-8")
        cls = kt.stem + "Kt"
        for m in pat.finditer(src):
            previews.append({"class": cls, "label": m.group(1), "func": m.group(2)})
    return previews


def parse_failures():
    fails = set()
    if not FAIL_LOG.exists():
        return fails
    for line in FAIL_LOG.read_text(encoding="utf-8", errors="replace").splitlines():
        m = re.match(r"[\w.]*\.(\w+ScreenshotTestKt) > (\w+) > \2 > (.+?) FAILED", line)
        if m:
            fails.add((m.group(1), m.group(2)))
    return fails


def safe_asset_name(idx: int, rel: str) -> str:
    stem = Path(rel).stem
    stem = re.sub(r"_[0-9a-f]{8}_0$", "", stem)
    stem = stem.replace(" ", "_").replace("/", "_")
    return f"{idx:03d}_{stem}.webp"


def main():
    before = {}
    for line in BEFORE.read_text(encoding="utf-8").splitlines():
        p = line.strip().split(None, 1)
        if len(p) == 2:
            before[p[1].strip()] = p[0]

    previews = parse_previews()
    fails = parse_failures()

    # Map preview function -> metadata
    by_func = {p["func"]: p for p in previews}

    # Collect all current reference files
    files = []
    for dp, _, fs in os.walk(REF_ROOT):
        for f in sorted(fs):
            if f.endswith(".png"):
                fp = Path(dp) / f
                rel = str(fp.relative_to(ROOT))
                files.append((rel, fp))
    files.sort(key=lambda x: (Path(x[0]).parent.name, Path(x[0]).name))

    entries = []
    for idx, (rel, fp) in enumerate(files, 1):
        cls = Path(rel).parent.name
        stem = Path(rel).stem
        func = stem.split("_", 1)[0]
        label = by_func.get(func, {}).get("label") or stem.split("_", 1)[1].rsplit("_", 2)[0]
        new_hash = sha256_file(fp)
        old_hash = before.get(rel)
        failed = (cls, func) in fails
        if failed:
            status = "failed_kept"
        elif old_hash is None:
            status = "changed"  # new image added this round
        elif old_hash != new_hash:
            status = "changed"
        else:
            status = "same"
        w, h = Image.open(fp).size
        entries.append(
            {
                "idx": idx,
                "rel": rel,
                "fp": fp,
                "class": cls,
                "func": func,
                "label": label,
                "status": status,
                "old": old_hash,
                "new": new_hash,
                "width": w,
                "height": h,
                "bytes": fp.stat().st_size,
                "asset": safe_asset_name(idx, rel),
            }
        )

    # Missing references (previews with no PNG)
    present_funcs = {e["func"] for e in entries}
    missing = []
    for p in previews:
        if p["func"] not in present_funcs:
            status = "failed_no_image" if (p["class"], p["func"]) in fails else "failed_no_image"
            missing.append(
                {
                    "class": p["class"],
                    "func": p["func"],
                    "label": p["label"],
                    "status": status,
                    "failed_now": (p["class"], p["func"]) in fails,
                }
            )

    # Write change-list.tsv
    CHANGE_TSV.parent.mkdir(parents=True, exist_ok=True)
    with CHANGE_TSV.open("w", encoding="utf-8") as out:
        out.write("status\tclass\tpreview_func\tlabel\tfile\told_sha256\tnew_sha256\n")
        for e in sorted(entries, key=lambda x: (x["status"] != "changed", x["class"], x["label"])):
            out.write(
                "\t".join(
                    [
                        e["status"],
                        e["class"],
                        e["func"],
                        e["label"],
                        e["rel"],
                        e["old"] or "",
                        e["new"],
                    ]
                )
                + "\n"
            )
        for m in sorted(missing, key=lambda x: (x["class"], x["func"])):
            out.write(
                "\t".join(
                    [
                        m["status"],
                        m["class"],
                        m["func"],
                        m["label"],
                        "",
                        "",
                        "",
                    ]
                )
                + "\n"
            )

    # Prepare gallery output
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    assets_dir = OUT_DIR / "assets"
    assets_dir.mkdir(exist_ok=True)
    # remove stale assets
    for old in assets_dir.glob("*.webp"):
        old.unlink()

    cards = []
    for e in entries:
        im = Image.open(e["fp"]).convert("RGB")
        # asset: full readable width 720
        wa = 720
        ha = max(1, round(im.height * wa / im.width))
        im_a = im.resize((wa, ha), Image.LANCZOS)
        im_a.save(assets_dir / e["asset"], "WEBP", quality=82, method=4)
        # inline thumbnail: width 480 for compact HTML
        wt = 480
        ht = max(1, round(im.height * wt / im.width))
        im_t = im.resize((wt, ht), Image.LANCZOS)
        buf = io.BytesIO()
        im_t.save(buf, "WEBP", quality=72, method=4)
        data = base64.b64encode(buf.getvalue()).decode("ascii")
        e["data_uri"] = f"data:image/webp;base64,{data}"

    # Sort cards: changed first (by class, label), then same, then failed
    order_status = {"changed": 0, "failed_kept": 1, "same": 2}
    entries_sorted = sorted(entries, key=lambda x: (order_status.get(x["status"], 3), x["class"], x["label"]))

    cards_html = []
    for e in entries_sorted:
        status = e["status"]
        badge_cls = {
            "changed": "b-change",
            "same": "b-same",
            "failed_kept": "b-fail",
        }.get(status, "b-same")
        cards_html.append(
            f"""<article class="card" data-status="{status}" data-search="{html.escape((e['label'] + ' ' + e['class'] + ' ' + e['func']).lower())}">
  <a class="shot" href="#" onclick="window.open(this.querySelector('img').src,'_blank');return false;">
    <img loading="lazy" src="{e['data_uri']}" alt="{html.escape(e['label'])}">
  </a>
  <div class="meta">
    <div class="title">{html.escape(e['label'])}</div>
    <div class="sub">{html.escape(e['class'].replace('ScreenshotTestKt',''))} · {e['width']}×{e['height']}</div>
    <span class="badge {badge_cls}">{STATUS_LABEL[status]}</span>
  </div>
</article>"""
        )

    counts = Counter(e["status"] for e in entries)
    n_changed = counts.get("changed", 0)
    n_same = counts.get("same", 0)
    n_failed_kept = counts.get("failed_kept", 0)
    n_missing = len(missing)
    failed_now = len(fails)
    failed_no_image_now = sum(1 for m in missing if m["failed_now"])
    baseline_missing = n_missing - failed_no_image_now
    summary = {
        "previews": len(previews),
        "refs": len(entries),
        "changed": n_changed,
        "same": n_same,
        "failed_kept": n_failed_kept,
        "failed_no_image": n_missing,
        "failed_no_image_now": failed_no_image_now,
        "baseline_missing": baseline_missing,
        "failed_total": failed_now,
    }

    # missing section
    missing_rows = []
    for m in sorted(missing, key=lambda x: (x["class"], x["func"])):
        reason = "本次渲染失败（layoutlib）" if m["failed_now"] else "基线即无参考图"
        missing_rows.append(
            f"<tr><td>{html.escape(m['class'].replace('ScreenshotTestKt',''))}</td><td>{html.escape(m['func'])}</td><td>{html.escape(m['label'])}</td><td>{reason}</td></tr>"
        )

    changed_labels = [e["label"] for e in entries if e["status"] == "changed"]
    changed_classes = Counter(e["class"].replace("ScreenshotTestKt", "") for e in entries if e["status"] == "changed")

    html_doc = f"""<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>清风工具箱 v2.6 R142 界面设计图</title>
<style>
:root{{--bg:#f5f5f7;--card:#fff;--ink:#1d1d1f;--sub:#6e6e73;--blue:#0071e3;--line:#d2d2d7;--green:#1f7a3d;--orange:#9a5b00;--red:#b42318;}}
*{{box-sizing:border-box}}
body{{margin:0;background:var(--bg);color:var(--ink);font:15px/1.5 -apple-system,BlinkMacSystemFont,"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif}}
header{{position:sticky;top:0;z-index:20;background:rgba(245,245,247,.92);backdrop-filter:blur(16px);border-bottom:1px solid var(--line);padding:14px 18px}}
h1{{font-size:20px;margin:0 0 4px}}
.sub{{color:var(--sub);font-size:13px}}
.stats{{display:flex;gap:8px;flex-wrap:wrap;margin-top:10px}}
.stat{{background:var(--card);border:1px solid var(--line);border-radius:999px;padding:4px 12px;font-size:13px}}
.stat b{{font-variant-numeric:tabular-nums}}
.toolbar{{display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-top:10px}}
button{{border:1px solid var(--line);background:var(--card);border-radius:999px;padding:6px 14px;font:inherit;cursor:pointer}}
button.active{{background:var(--blue);color:#fff;border-color:var(--blue)}}
input{{border:1px solid var(--line);border-radius:999px;padding:6px 12px;font:inherit;min-width:180px;background:#fff}}
main{{padding:16px}}
.grid{{display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:14px}}
.card{{background:var(--card);border:1px solid var(--line);border-radius:18px;overflow:hidden;display:flex;flex-direction:column}}
.card.hide{{display:none}}
.shot{{display:block;background:#e9e9ee;overflow:hidden;max-height:520px}}
.shot img{{display:block;width:100%;height:auto}}
.meta{{padding:10px 12px 12px}}
.title{{font-weight:650;font-size:14px;line-height:1.35}}
.meta .sub{{font-size:11px;margin:2px 0 8px}}
.badge{{display:inline-block;font-size:11px;border-radius:999px;padding:2px 8px;font-weight:600}}
.b-change{{background:#e7f6ec;color:var(--green)}}
.b-same{{background:#eef0f4;color:var(--sub)}}
.b-fail{{background:#fff1e6;color:var(--orange)}}
section{{margin-top:26px}}
h2{{font-size:17px;margin:0 0 10px}}
table{{width:100%;border-collapse:collapse;background:#fff;border:1px solid var(--line);border-radius:12px;overflow:hidden;font-size:13px}}
th,td{{text-align:left;padding:8px 10px;border-bottom:1px solid var(--line)}}
th{{background:#fafafa}}
footer{{color:var(--sub);font-size:12px;padding:20px 16px 40px;text-align:center}}
</style>
</head>
<body>
<header>
  <h1>清风工具箱 v2.6 · R142 界面设计图</h1>
  <div class="sub">由当前源码离线渲染全部 Compose 预览 · 生成时间 2026-12-27 · 对比基线：backups/r142-ui-shots/before.sha256</div>
  <div class="stats">
    <span class="stat">预览 <b>{summary['previews']}</b></span>
    <span class="stat">当前截图 <b>{summary['refs']}</b></span>
    <span class="stat">本轮变化 <b>{summary['changed']}</b></span>
    <span class="stat">与基线一致 <b>{summary['same']}</b></span>
    <span class="stat">本次渲染失败 <b>{summary['failed_total']}</b>（沿用旧图 {summary['failed_kept']} · 无图 {summary['failed_no_image_now']}）</span>
    <span class="stat">无参考图预览 <b>{summary['failed_no_image']}</b>（含基线即无图 {summary['baseline_missing']}）</span>
  </div>
  <div class="toolbar">
    <button class="active" data-filter="all">全部 {summary['refs']}</button>
    <button data-filter="changed">只看本轮变化 {summary['changed']}</button>
    <button data-filter="same">与基线一致 {summary['same']}</button>
    <button data-filter="failed_kept">渲染失败·沿用旧图 {summary['failed_kept']}</button>
    <input id="q" placeholder="搜索界面名 / 类名…">
  </div>
</header>
<main>
  <section id="gallery">
    <h2>界面截图（本轮变化优先）</h2>
    <div class="grid">
    {''.join(cards_html)}
    </div>
  </section>
  <section id="missing">
    <h2>无参考图预览（{summary['failed_no_image']} 项：本次渲染失败 {summary['failed_no_image_now']} 项 + 基线即无图 {summary['baseline_missing']} 项）</h2>
    <table><thead><tr><th>测试类</th><th>预览函数</th><th>界面</th><th>说明</th></tr></thead><tbody>
    {''.join(missing_rows)}
    </tbody></table>
  </section>
</main>
<footer>离线渲染：:app:updateDebugScreenshotTest（JDK 21 / layoutlib）；点击截图可在新窗口打开内嵌预览图，`assets/` 目录提供 720px WebP 原图。预览不等于真机截图，系统栏/权限弹窗/相机/网络流媒体等未在布局预览中运行。</footer>
<script>
const cards=[...document.querySelectorAll('.card')];
let filter='all';
function apply(){{
  const q=document.getElementById('q').value.trim().toLowerCase();
  cards.forEach(c=>{{
    const okF = filter==='all' || c.dataset.status===filter;
    const okQ = !q || c.dataset.search.includes(q);
    c.classList.toggle('hide', !(okF&&okQ));
  }});
}}
document.querySelectorAll('button[data-filter]').forEach(b=>b.addEventListener('click',()=>{{
  filter=b.dataset.filter; document.querySelectorAll('button[data-filter]').forEach(x=>x.classList.toggle('active',x===b)); apply();
}}));
document.getElementById('q').addEventListener('input',apply);
</script>
</body>
</html>
"""
    (OUT_DIR / "index.html").write_text(html_doc, encoding="utf-8")

    # 索引.txt
    idx_lines = [
        "清风工具箱 v2.6 · R142 界面设计图索引",
        "生成时间：2026-12-27",
        f"预览函数：{summary['previews']}；当前截图：{summary['refs']}；本轮变化：{summary['changed']}；与基线一致：{summary['same']}；本次渲染失败：{summary['failed_total']}（沿用旧图 {summary['failed_kept']}，无图 {summary['failed_no_image_now']}）；基线即无图：{summary['baseline_missing']}；无参考图合计：{summary['failed_no_image']}",
        "变化分布：" + "、".join(f"{k} {v}" for k, v in sorted(changed_classes.items(), key=lambda x: (-x[1], x[0]))),
        "",
        "== 本轮变化（73） ==",
    ]
    for e in [x for x in entries_sorted if x["status"] == "changed"]:
        idx_lines.append(
            f"{e['idx']:03d}\t{e['label']}\t{e['class'].replace('ScreenshotTestKt','')}\t{e['width']}x{e['height']}\t{e['bytes']} bytes\tsha256:{e['new'][:12]}\tassets/{e['asset']}"
        )
    idx_lines += ["", "== 与基线一致（54） =="]
    for e in entries_sorted:
        if e["status"] == "same":
            idx_lines.append(f"{e['idx']:03d}\t{e['label']}\t{e['class'].replace('ScreenshotTestKt','')}\tassets/{e['asset']}")
    idx_lines += ["", "== 渲染失败（11） =="]
    for m in sorted(missing, key=lambda x: (x["class"], x["func"])):
        idx_lines.append(f"无图\t{m['label']}\t{m['class'].replace('ScreenshotTestKt','')}\t{m['func']}\t{'本次 layoutlib 渲染失败' if m['failed_now'] else '基线即无参考图'}")
    for e in entries_sorted:
        if e["status"] == "failed_kept":
            idx_lines.append(f"沿用旧图\t{e['label']}\t{e['class'].replace('ScreenshotTestKt','')}\t{e['func']}\t本次 layoutlib 渲染失败，保留基线旧图")
    (OUT_DIR / "索引.txt").write_text("\n".join(idx_lines) + "\n", encoding="utf-8")

    # Zip original PNGs of changed previews (clean sequential names)
    with zipfile.ZipFile(CHANGE_ZIP, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=1) as z:
        for i, e in enumerate([x for x in entries_sorted if x["status"] == "changed"], 1):
            stem = Path(e["rel"]).stem
            stem = re.sub(r"_[0-9a-f]{8}_0$", "", stem)
            arc = f"{i:02d}_{stem}.png"
            z.write(e["fp"], arc)

    print("SUMMARY", summary)
    print("changed classes", dict(changed_classes))
    print("gallery", OUT_DIR / "index.html", (OUT_DIR / "index.html").stat().st_size)
    print("zip", CHANGE_ZIP, CHANGE_ZIP.stat().st_size)
    print("missing", [(m["class"], m["func"], m["failed_now"]) for m in missing])


if __name__ == "__main__":
    main()