"""Juru Town. Python 3.9+, no packages or network. Usage: python town.py -h"""
import argparse
import csv
import math
import os
from pathlib import Path
import re
import statistics as stats
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent
A = "photon_v1.4_juru.zip"
B = "photon_v1.4_juru_town_r1.zip"
R2 = "photon_v1.4_juru_town_r2.zip"
BUDGET_MS = 1000 / 60


def folder(path):
    if path:
        dest = Path(path).expanduser()
    else:
        root = Path(os.environ.get("LOCALAPPDATA", "."))/"JuruMarble"/"PrismLauncher"/"instances"
        matches = [p.parent for p in root.glob("*/*/shaderpacks/" + A)
                   if p.parent.parent.name in ("minecraft", ".minecraft")]
        if len(matches) != 1:
            raise SystemExit("Specify your shaderpacks folder explicitly. Matches: " + str(matches))
        dest = matches[0]
    if not (dest/A).is_file():
        raise SystemExit("Expected " + A + " in " + str(dest))
    return dest


def install(path, candidate=B, probe=False):
    dest = folder(path)
    prefs = dest/(A + ".txt")
    if (dest/candidate).exists() or (dest/(candidate + ".txt")).exists():
        raise SystemExit("Already exists. Back up and move the trial ZIP and its TXT before retrying.")
    with ZipFile(ROOT/candidate) as z:
        if z.testzip() is not None or "LICENSE" not in z.namelist():
            raise SystemExit("Invalid shader ZIP")
    payload = (ROOT/candidate).read_bytes()
    settings = prefs.read_bytes() if prefs.is_file() else b"COLORED_LIGHTS=true\r\n"
    files = [(dest/candidate, payload), (dest/(candidate+".txt"), settings)]
    if probe:
        mods = dest.parent/"mods"
        jar = ROOT/"juru-frame-probe.jar"
        if not mods.is_dir() or any(mods.glob("juru-frame-probe*.jar")):
            raise SystemExit("Check the mods folder and remove any previous frame probe first.")
        if not jar.is_file():
            raise SystemExit("Build frame_probe or use the trial bundle with juru-frame-probe.jar.")
        with ZipFile(jar) as z:
            if z.testzip() is not None or "kr/juru/frameprobe/FrameProbe.class" not in z.namelist():
                raise SystemExit("Invalid frame probe")
        files.append((mods/jar.name, jar.read_bytes()))
    created = []
    try:
        for target, data in files:
            with target.open("xb") as f:
                created.append(target)
                f.write(data)
            if target.read_bytes() != data:
                raise OSError("Verification failed")
    except Exception:
        for p in created:
            p.unlink(missing_ok=True)
        raise
    if probe:
        print("Frame probe installed. Ctrl+F8 starts a local recording.")
    print("Installed in", dest)
    print("Original options copied." if prefs.is_file() else "No source TXT. New pack uses COLORED_LIGHTS=true.")
    print("Select", candidate, "in Iris. The original pack and iris.properties are unchanged.")


def settings(data):
    return {k.strip():v.strip() for line in data.decode("latin-1").splitlines()
            if not line.lstrip().startswith(("#","!")) and "=" in line
            for k,v in [line.split("=",1)]}


def check(path, candidate=B):
    dest = folder(path)
    active = settings((dest.parent/"config"/"iris.properties").read_bytes())
    print("Iris", {k:active.get(k) for k in ["enableShaders","shaderPack","maxShadowRenderDistance"]})
    pairs = []
    for name in (A,candidate):
        if not (dest/name).is_file():
            raise SystemExit("Missing shader pack " + name)
        p = dest/(name+".txt")
        opt = settings(p.read_bytes()) if p.exists() else {}
        pairs.append(opt)
        print(name, "COLORED_LIGHTS =", opt.get("COLORED_LIGHTS","false (shader default)"))
    diff = [k for k in sorted(set(pairs[0]) | set(pairs[1])) if pairs[0].get(k)!=pairs[1].get(k)]
    print("Option differences:",diff)
    log = dest.parent/"logs"/"latest.log"
    if log.exists():
        events = [l for l in log.read_text(errors="replace").splitlines()
                  if any(i in l for i in ("Using shaderpack:", "Failed to create shader rendering pipeline","failed to link","Too much shared memory used","Shaders are disabled"))]
        print("Last shader log events:")
        print("\n".join(events[-6:]) or "none")


def profile(p):
    with ZipFile(p) as z:
        k = next((k for k in z.namelist() if k.endswith("client/profiling.txt")), None)
        if k is None or z.getinfo(k).file_size > 32*1024**2:
            raise ValueError("client/profiling.txt missing or too large")
        text = z.read(k).decode("utf-8-sig",errors="replace")
        system = {}
        info = next((n for n in z.namelist() if n.split("/")[-1] == "system.txt"), None)
        if info and z.getinfo(info).file_size < 2*1024**2:
            for line in z.read(info).decode("utf-8-sig", errors="replace").splitlines():
                key, _, value = line.strip().partition(": ")
                if key in ("Graphics Device", "Loaded Shaderpack", "Window size"):
                    system[key] = value
    out = {}
    for l in text.splitlines():
        match = re.match(r"^\[(\d+)\][ |]+([^()]+)\((\d+)/[^)]+\) - [\d.]+%/([\d.]+)%",l)
        if not match: continue
        depth, name, count, share = match.groups()
        if (depth,name) in {("02","world"),("04","prepareFeatures"),("06","Entity Model"),("06","Item")}:
            out.setdefault(name+" %",float(share))
    if not out: raise ValueError("Different profiler layout; inspect client/profiling.txt")
    return {**out, **system}


def probe_info(path, count):
    # Only read our optional sidecar, never infer GPU or shader from a filename.
    txt = path.with_suffix(".txt")
    if not txt.is_file() or txt.stat().st_size > 16384:
        return {}
    fields = dict(line.split("=", 1) for line in txt.read_text(encoding="utf-8-sig",
                  errors="replace").splitlines() if "=" in line)
    if fields.get("source") != "Minecraft.renderFrame TAIL" or fields.get("frames") != str(count):
        return {}
    return {k:fields[k] for k in ("renderer","framebuffer","shader","render_distance",
            "effective_render_distance","vsync","fps_limit") if k in fields}


def frametimes(p):
    with p.open(encoding="utf-8-sig",newline="") as f:
        rows=csv.DictReader(f)
        col=next((n for n in ["MsBetweenPresents","FrameTime","frametime_ms","Frametime (ms)"] if n in (rows.fieldnames or [])),None)
        if not col: raise ValueError("Expected a frame interval column in ms (PresentMon or frametime_ms)")
        frames=[]
        for row in rows:
            if row.get("Application") and row["Application"].lower().split(chr(92))[-1] not in ("javaw.exe","java.exe","java","javaw"):
                continue
            try: x=float(row[col])
            except (ValueError, TypeError): continue
            if math.isfinite(x) and x>0: frames.append(x)
    if not frames: raise ValueError("No positive Java frame intervals")
    frames.sort()
    q=lambda t:round(frames[math.ceil(t*len(frames))-1],3)
    slow = sum(ms > BUDGET_MS for ms in frames)
    last_percent = frames[-math.ceil(.01*len(frames)):]
    return {"frames":len(frames), "seconds":round(sum(frames)/1000,2),
            "FPS":round(1000/stats.mean(frames),2), "P50 ms":q(.50),
            "P95 ms":q(.95), "P99 ms":q(.99), "max ms":round(frames[-1],3),
            "slowest 1% FPS":round(1000/stats.mean(last_percent),2),
            "over 60 FPS budget":slow, "over budget %":round(100*slow/len(frames),3),
            ">50 ms":sum(i>50 for i in frames), **probe_info(p, len(frames))}


def report(paths, output):
    files=[]
    for p in paths:
        files.extend(sorted(i for i in p.iterdir() if i.suffix.lower() in (".zip",".csv") and i.resolve()!=output.resolve()) if p.is_dir() else [p])
    results=[]
    for p in files:
        try:
            if p.suffix.lower() not in (".zip",".csv"): raise ValueError("Expected ZIP or CSV")
            result=profile(p) if p.suffix.lower()==".zip" else frametimes(p)
        except Exception as ex:
            print("Skipped",p.name,ex)
            continue
        results.append({"capture":p.name,**result})
        print(p.name,result)
    if not results: raise SystemExit("No supported input")
    with output.open("x",encoding="utf-8-sig",newline="") as f:
        w=csv.DictWriter(f,fieldnames=list(dict.fromkeys(k for row in results for k in row)))
        w.writeheader()
        for row in results:
            for key, value in row.items():
                if isinstance(value,str) and value.lstrip().startswith(('=','+','-','@')):
                    row[key] = "'" + value
            w.writerow(row)
    print("Saved",output)


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    sub=parser.add_subparsers(dest="action",required=True)
    for command in ["install","check"]:
        task = sub.add_parser(command)
        if command == "install":
            task.add_argument("--probe", action="store_true", help="Also install juru-frame-probe.jar")
        task.add_argument("--r2", action="store_true", help="Use Photon Town R2")
        task.add_argument("folder",nargs="?",help="Prism shaderpacks folder")
    rpt=sub.add_parser("report")
    rpt.add_argument("input",nargs="+",type=Path)
    rpt.add_argument("-o",type=Path,default=Path("town-results.csv"))
    a=parser.parse_args()
    if a.action=="report":report(a.input,a.o)
    elif a.action=="install":install(a.folder, R2 if a.r2 else B, a.probe)
    else:check(a.folder, R2 if a.r2 else B)
