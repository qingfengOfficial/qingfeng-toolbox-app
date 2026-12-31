#!/usr/bin/env bash
# R115：给云端音源清单做分离签名（ECDSA P-256 / SHA-256），并本地自检 + 线上回读校验。
#
# 为什么必须有：清单里的 sha256 只能证明「下载到的脚本」与「清单写的一致」。清单仓库本身被改时，
# 攻击者可以把自己的脚本哈希写进清单。签名把信任根换成应用内置公钥：
#   内置公钥 → 清单（.sig 验签）→ 脚本 sha256 → 脚本。
#
# 用法：
#   bash deploy/sign_catalog.sh              # 签名 + 本地验签 + 打印指纹
#   bash deploy/sign_catalog.sh --publish    # 追加：上传 .sig 到 GitHub 仓库并用线上地址回读校验
#
# 前置：
#   - 私钥：$QF_SIGN_KEY（默认 ~/.config/qingfeng/music-catalog-signing-key.pem，chmod 600，绝不进仓库）
#   - 公钥要与 App 内置的 MusicCloudSignature.PUBLIC_KEYS 一致（脚本会比对指纹）
#   - 发布需要 $GITHUB_TOKEN 或 ~/.github-token
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CATALOG="$ROOT/deploy/music-sources.json"
SIG="$CATALOG.sig"
KEY="${QF_SIGN_KEY:-$HOME/.config/qingfeng/music-catalog-signing-key.pem}"
PUB="${KEY%.pem}.pub.pem"
REPO="${QF_REPO:-qingfengOfficial/qingfeng-music-sources}"
RAW="https://raw.githubusercontent.com/$REPO/main"

[ -f "$CATALOG" ] || { echo "缺少清单：$CATALOG" >&2; exit 1; }
[ -f "$KEY" ] || { echo "缺少私钥：$KEY（先 openssl ecparam -name prime256v1 -genkey -noout -out $KEY）" >&2; exit 1; }
[ -f "$PUB" ] || openssl ec -in "$KEY" -pubout -out "$PUB" 2>/dev/null

# 1) 签名字节必须与「应用读到的 UTF-8 文本字节」一致：确认无 BOM、无 CRLF、是合法 UTF-8
python3 - "$CATALOG" <<'PY'
import sys
raw = open(sys.argv[1], 'rb').read()
assert not raw.startswith(b'\xef\xbb\xbf'), '清单带 BOM，应用解出的字节会与签名不符'
assert b'\r\n' not in raw, '清单是 CRLF，改成 LF 再签'
raw.decode('utf-8')
print('  字节自检：无 BOM / LF / 合法 UTF-8 ·', len(raw), 'B')
PY

# 2) 签名 + 3) 本地验签
openssl dgst -sha256 -sign "$KEY" -out /tmp/qf-catalog.sig.bin "$CATALOG"
openssl dgst -sha256 -verify "$PUB" -signature /tmp/qf-catalog.sig.bin "$CATALOG"
base64 -w0 /tmp/qf-catalog.sig.bin > "$SIG"
echo "  分离签名：$SIG（$(wc -c < "$SIG") B base64）"

# 4) 公钥指纹 vs App 内置公钥
openssl ec -pubin -in "$PUB" -outform DER 2>/dev/null | base64 -w0 > /tmp/qf-pub.spki.b64
python3 - "$ROOT" <<'PY'
import base64, hashlib, re, sys, pathlib
root = pathlib.Path(sys.argv[1])
spki = open('/tmp/qf-pub.spki.b64').read().strip()
kt = (root / 'app/src/main/java/com/toolbox/allinone/media/MusicCloudSignature.kt').read_text(encoding='utf-8')
built = ''.join(re.findall(r'"([A-Za-z0-9+/=]{20,})"', kt))
fp = hashlib.sha256(base64.b64decode(spki)).hexdigest()[:8]
print('  公钥指纹：', fp, '（App 内置一致：%s）' % (built == spki))
if built != spki:
    print('  !! App 内置公钥与本地私钥不配对，装机后会全部验签失败', file=sys.stderr)
    sys.exit(1)
PY

if [ "${1:-}" = "--publish" ]; then
  TOKEN="${GITHUB_TOKEN:-$(cat "$HOME/.github-token" 2>/dev/null || true)}"
  [ -n "$TOKEN" ] || { echo "缺少 token：export GITHUB_TOKEN=... 或放 ~/.github-token" >&2; exit 1; }
  python3 - "$REPO" "$SIG" "$TOKEN" <<'PY'
import base64, json, sys, urllib.error, urllib.request
repo, sig_path, tok = sys.argv[1], sys.argv[2], sys.argv[3]
content = base64.b64encode(open(sig_path, 'rb').read()).decode()
url = f'https://api.github.com/repos/{repo}/contents/music-sources.json.sig'
hdr = {'Authorization': 'Bearer ' + tok, 'Accept': 'application/vnd.github+json', 'User-Agent': 'qf-sign'}
try:  # 覆盖已存在文件必须带既有 sha
    with urllib.request.urlopen(urllib.request.Request(url, headers=hdr), timeout=25) as r:
        sha = json.loads(r.read())['sha']
except urllib.error.HTTPError as e:
    if e.code != 404:
        raise
    sha = None
body = {'message': 'sign catalog (ECDSA P-256 detached .sig)', 'content': content}
if sha:
    body['sha'] = sha
req = urllib.request.Request(url, data=json.dumps(body).encode(), method='PUT', headers=hdr)
with urllib.request.urlopen(req, timeout=25) as r:
    print('  已上传 .sig · commit', json.loads(r.read())['commit']['sha'][:10])
PY
  # 5) 线上回读：不看字节是否相同（ECDSA 每次签名随机，重签必然产生新字节，两者都合法），
  #    只看「线上清单 + 线上签名」能不能用本地公钥验通——这才是装机后真正发生的事。
  for base in "$RAW" "https://cdn.jsdelivr.net/gh/$REPO@main"; do
    printf '  回读 %s -> ' "$base"
    if curl -fsS -o /tmp/qf-online.json "$base/music-sources.json" &&
       curl -fsS -o /tmp/qf-online.sig.b64 "$base/music-sources.json.sig"; then
      base64 -d /tmp/qf-online.sig.b64 > /tmp/qf-online.sig 2>/dev/null || cp /tmp/qf-online.sig.b64 /tmp/qf-online.sig
      if openssl dgst -sha256 -verify "$PUB" -signature /tmp/qf-online.sig /tmp/qf-online.json >/dev/null 2>&1; then
        same=$(cmp -s /tmp/qf-online.json "$CATALOG" && echo '清单与本地一致' || echo '清单与本地不同（CDN 旧副本或本地未上传）')
        echo "验签通过 · $same"
      else
        echo '!! 线上验签失败：签名与清单不配对，或公钥已轮换未同步'
      fi
    else
      echo '!! 回读失败（网络或文件缺失）'
    fi
  done
fi

echo "完成。改动清单后**必须**重跑本脚本并上传 .sig，否则应用会 fail closed 回退到内置兜底清单。"
