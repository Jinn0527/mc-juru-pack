"""큰 영상 파일을 모드팩·리소스팩과 따로 받게 한다.

media/ 의 파일을 바꾼 뒤 `python tools/media.py` 를 실행하면 modpack/modrinth.index.json 에
주소와 해시를 적는다 (versionId 는 직접 올릴 것). 내용이 그대로면 Prism 이 다시 받지 않는다.
release.yml 은 `--build 폴더` 로 같은 파일을 만들어 media 릴리스에 올린다.
"""
import hashlib, json, pathlib, sys, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
INDEX = ROOT / "modpack/modrinth.index.json"
URL = "https://github.com/Jinn0527/mc-juru-pack/releases/download/media/"
MARK = "juru-media/"


def pack_memory(out):
    """어느 컴퓨터에서 만들어도 바이트까지 같은 무압축 zip."""
    files = sorted((ROOT / "media/memory").iterdir(), key=lambda p: p.name)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_STORED) as z:
        for f in files:
            info = zipfile.ZipInfo(f.name, (2000, 1, 1, 0, 0, 0))
            info.create_system = 3
            info.external_attr = 0o644 << 16
            z.writestr(info, f.read_bytes())


def build(out):
    out.mkdir(parents=True, exist_ok=True)
    pack_memory(out / "memory.zip")
    sources = [
        (out / "memory.zip", "memory.zip"),
        (ROOT / "media/finale/film.jf", "film.jf"),
        (ROOT / "media/finale/music.wav", "music.wav"),
        (ROOT / "media/midnight/newyear.jf", "newyear.jf"),
    ]
    entries = []
    for src, name in sources:
        data = src.read_bytes()
        sha512 = hashlib.sha512(data).hexdigest()
        stem, ext = name.split(".")
        asset = f"{stem}-{sha512[:12]}.{ext}"
        (out / asset).write_bytes(data)
        entries.append({
            "path": MARK + name,
            "hashes": {"sha1": hashlib.sha1(data).hexdigest(), "sha512": sha512},
            "env": {"client": "required", "server": "unsupported"},
            "downloads": [URL + asset],
            "fileSize": len(data),
        })
    (out / "memory.zip").unlink()
    return entries


def main():
    index = json.loads(INDEX.read_text(encoding="utf-8"))
    if len(sys.argv) == 3 and sys.argv[1] == "--build":
        entries = build(pathlib.Path(sys.argv[2]))
        if [f for f in index["files"] if f["path"].startswith(MARK)] != entries:
            sys.exit("media/ 와 modrinth.index.json 이 다릅니다. python tools/media.py 를 실행한 뒤 함께 커밋하세요.")
        return
    import tempfile
    with tempfile.TemporaryDirectory() as tmp:
        entries = build(pathlib.Path(tmp))
    index["files"] = [f for f in index["files"] if not f["path"].startswith(MARK)] + entries
    INDEX.write_text(json.dumps(index, ensure_ascii=False, indent=4), encoding="utf-8", newline="\n")
    for e in entries:
        print(e["path"], round(e["fileSize"] / 1048576, 1), "MB", e["downloads"][0])


if __name__ == "__main__":
    main()
