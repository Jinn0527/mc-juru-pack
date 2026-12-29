"""Run python -m unittest test_town from tools/town_local."""
from contextlib import redirect_stdout
import csv
from io import StringIO
import tempfile
from pathlib import Path
import unittest
from unittest.mock import patch
from zipfile import ZipFile

import town


class Trial(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.dest = self.root/"shaderpacks"
        self.dest.mkdir()
        (self.root/"mods").mkdir()
        (self.dest/town.A).write_bytes(b"source")
        with ZipFile(self.root/town.R2, "w") as shader:
            shader.writestr("LICENSE", "test")
        with ZipFile(self.root/"juru-frame-probe.jar", "w") as probe:
            probe.writestr("kr/juru/frameprobe/FrameProbe.class", b"fixture")
        redirect = patch.object(town, "ROOT", self.root)
        redirect.start()
        self.addCleanup(redirect.stop)

    def test_r3_inherits_options_and_preserves_r2(self):
        original = b"COLORED_LIGHTS=true\r\nVL_RENDER_SCALE=0.75\r\nSKY_REFLECTIONS=false\r\n"
        (self.dest/(town.A+".txt")).write_bytes(original)
        (self.dest/town.R2).write_bytes(b"keep me")
        with ZipFile(self.root/town.R3, "w") as z:
            z.writestr("LICENSE", "test")
            z.writestr(town.SKY_SOURCE, "#ifdef SKY_REFLECTIONS")
        town.install(self.dest, town.R3)
        self.assertEqual((self.dest/town.R2).read_bytes(), b"keep me")
        self.assertEqual((self.dest/(town.R3+".txt")).read_bytes(), original)
        self.assertEqual((self.dest/(town.A+".txt")).read_bytes(), original)
        with self.assertRaises(SystemExit):
            town.install(self.dest, town.R3)

    def test_options_and_existing_install(self):
        original = b"COLORED_LIGHTS=false\r\nVL_RENDER_SCALE=0.75\r\n"
        (self.dest/(town.A+".txt")).write_bytes(original)
        town.install(self.dest, town.R2, True)
        self.assertEqual((self.dest/(town.R2+".txt")).read_bytes(), original)
        self.assertTrue((self.root/"mods/juru-frame-probe.jar").is_file())
        with self.assertRaises(SystemExit):
            town.install(self.dest, town.R2)
        self.assertEqual((self.dest/town.A).read_bytes(), b"source")
        self.assertEqual((self.dest/(town.A+".txt")).read_bytes(), original)

    def test_existing_probe_does_not_leave_partial_install(self):
        other = self.root/"mods/juru-frame-probe-1.0.jar"
        other.write_bytes(b"existing")
        with self.assertRaises(SystemExit):
            town.install(self.dest, town.R2, True)
        self.assertFalse((self.dest/town.R2).exists())
        self.assertEqual(other.read_bytes(), b"existing")

    def add_ui(self):
        with ZipFile(self.root/"mods/renamed-ui.jar", "w") as ui:
            ui.writestr("kr/jurumarble/ui/ColoredLights.class", b"fixture")

    def check_output(self):
        with redirect_stdout(StringIO()) as output:
            town.check(self.dest, town.R2)
        return output.getvalue()

    def test_r2_options_before_ui_first_launch(self):
        self.add_ui()
        source = self.dest/(town.A+".txt")
        original = b"COLORED_LIGHTS=false\nSKY_REFLECTIONS=false"
        source.write_bytes(original)
        town.install(self.dest, town.R2)
        trial = town.settings((self.dest/(town.R2+".txt")).read_bytes())
        self.assertEqual(trial, {"COLORED_LIGHTS":"true", "SKY_REFLECTIONS":"false"})
        self.assertEqual(source.read_bytes(), original)
        self.assertIn("Option differences: []", self.check_output())
        self.assertFalse((self.root/"config").exists())

    def test_r2_no_source_txt_before_first_launch(self):
        self.add_ui()
        town.install(self.dest, town.R2)
        self.assertEqual((self.dest/(town.R2+".txt")).read_bytes(), b"COLORED_LIGHTS=true\r\n")
        self.assertFalse((self.dest/(town.A+".txt")).exists())
        self.assertIn("First Juru UI launch pending", self.check_output())

    def test_r2_no_source_txt_after_ui_first_launch(self):
        self.add_ui()
        marker = self.root/"config/jurumarble_colored_lights.txt"
        marker.parent.mkdir()
        marker.write_bytes(b"do not alter")
        town.install(self.dest, town.R2)
        self.assertEqual((self.dest/(town.R2+".txt")).read_bytes(), b"")
        self.assertEqual(marker.read_bytes(), b"do not alter")
        self.assertFalse((self.dest/(town.A+".txt")).exists())
        self.assertIn("COLORED_LIGHTS=false", self.check_output())

    def test_r2_defaults_when_ui_is_absent(self):
        town.install(self.dest, town.R2)
        trial = self.dest/(town.R2+".txt")
        self.assertEqual(trial.read_bytes(), b"")
        trial.write_bytes(b"COLORED_LIGHTS=false\nSKY_REFLECTIONS=true\n")
        self.assertIn("Option differences: []", self.check_output())
        trial.write_bytes(b"COLORED_LIGHTS=true\n")
        self.assertIn("Option differences: ['COLORED_LIGHTS']", self.check_output())

    def test_r1_no_source_txt_keeps_previous_default(self):
        with ZipFile(self.root/town.B, "w") as shader:
            shader.writestr("LICENSE", "test")
        town.install(self.dest)
        self.assertEqual((self.dest/(town.B+".txt")).read_bytes(), b"COLORED_LIGHTS=true\r\n")

    def test_existing_trial_txt_prevents_install(self):
        trial = self.dest/(town.R2+".txt")
        trial.write_bytes(b"custom")
        with self.assertRaises(SystemExit):
            town.install(self.dest, town.R2, True)
        self.assertEqual(trial.read_bytes(), b"custom")
        self.assertFalse((self.dest/town.R2).exists())
        self.assertFalse((self.root/"mods/juru-frame-probe.jar").exists())

    def test_r2_sky_revisions(self):
        for directive, expected in [
                ("#if defined SKY_REFLECTIONS && defined WORLD_OVERWORLD", "WARNING: Old R2"),
                ("#ifdef SKY_REFLECTIONS", "R2 SKY_REFLECTIONS option reference present")]:
            with ZipFile(self.dest/town.R2, "w") as shader:
                shader.writestr(town.SKY_SOURCE, directive + "\r\n    #define JURU_SKY_TERM sky_reflection\r\n")
            self.assertIn(expected, self.check_output())

    def test_frame_intervals(self):
        data = self.root/"capture.csv"
        intervals = ["10"] * 97 + ["16.666666", "16.666667", "55"]
        data.write_text("frametime_ms\n" + "\n".join(intervals), encoding="utf-8")
        note = data.with_suffix(".txt")
        note.write_text("source=Minecraft.renderFrame TAIL\nframes=100\nshader=test.zip\n", encoding="utf-8")
        result = town.frametimes(data)
        self.assertEqual(result["over budget %"], 2)
        self.assertEqual(result[">50 ms"], 1)
        self.assertEqual(result["P99 ms"], 16.667)
        self.assertEqual(result["slowest 1% FPS"], 18.18)
        self.assertEqual(result["shader"], "test.zip")
        note.write_text("source=Minecraft.renderFrame TAIL\nframes=99\nshader=wrong\n", encoding="utf-8")
        self.assertNotIn("shader", town.frametimes(data))

    def test_probe_11_report(self):
        data = self.root/"run.csv"
        data.write_text("frametime_ms\n16.666666\n16.666667\n", encoding="utf-8")
        note = data.with_suffix(".txt")
        summary = ("source=Minecraft.renderFrame TAIL\nframes=2\nrun_status=complete\n"
                   "mode=integrated\ndiagnostics=true\nslow_frames=1\nspikes_rows=1\n"
                   "gc_count=1\ngc_time_ms=3\nslow_frames_with_gc=1\nframe_thread_cpu_percent=\n"
                   "slow_frames_with_integrated_tick_over_50ms=1\nintegrated_tick_max_ms=58.2\n"
                   "warmup_elapsed_s=5.1\nshader==unsafe\nplayer=private\n")
        note.write_text(summary, encoding="utf-8")
        data.with_suffix(".spikes.tsv").write_text("ignored", encoding="utf-8")
        output = self.root/"out.csv"
        town.report([self.root], output)
        with output.open(encoding="utf-8-sig", newline="") as stream:
            rows = list(csv.DictReader(stream))
        self.assertEqual(len(rows), 1)
        row, = rows
        self.assertEqual(row["over 60 FPS budget"], "1")
        self.assertEqual(row["frame_thread_cpu_percent"], "")
        self.assertEqual(row["shader"], "'=unsafe")
        self.assertNotIn("player", row)
        for key, val in dict(line.split("=", 1) for line in summary.splitlines()).items():
            if key not in ("player", "source", "shader"):
                self.assertEqual(row[key], val)
        note.write_text(summary.replace("complete", "cancelled"), encoding="utf-8")
        self.assertNotIn("mode", town.frametimes(data))
        with self.assertRaises(FileExistsError):
            town.report([data], output)

    def test_profile_has_hardware_and_shader(self):
        fixture = self.root/"recording.zip"
        with ZipFile(fixture, "w") as archive:
            archive.writestr("system.txt", "Graphics Device: software\nLoaded Shaderpack: (off)\n")
            archive.writestr("client/profiling.txt", "[04] |   prepareFeatures(305/1) - 54.56%/25.73%\n")
        result = town.profile(fixture)
        self.assertEqual(result["prepareFeatures %"], 25.73)
        self.assertEqual(result["Graphics Device"], "software")
        self.assertEqual(result["Loaded Shaderpack"], "(off)")

    def test_contiguous_slow_frames_and_60hz_boundary(self):
        data = self.root/"case.csv"
        data.write_text("frametime_ms\n16.666666\n16.666667\n30\n12\n27\n")
        result = town.frametimes(data)
        self.assertEqual(result["over 60 FPS budget"], 3)
        self.assertEqual(result["longest slow streak ms"], 46.667)
        self.assertEqual(result["3070 Laptop 1080p run"], "missing probe data")

    def test_measurement_scope(self):
        info = dict(renderer="NVIDIA GeForce RTX 3070 Laptop GPU/PCIe/SSE2", shader=town.R2,
                    framebuffer="1920x1080", allow_unfocused="false", unfocused_frames="0",
                    run_status="complete", warmup_s="5")
        self.assertEqual(town.target_run({**info, "shader": town.R3}, 30_000, 0), "within budget")
        self.assertEqual(town.target_run({**info, "shader": town.R3}, 30_000, 1), "over budget")
        self.assertEqual(town.target_run(info, 30_000, 0), "within budget")
        self.assertEqual(town.target_run(info, 30_000, 1), "over budget")
        self.assertEqual(town.target_run(info, 29_999.999, 0), "short capture")
        for key, value in [("renderer", "RTX 3070"), ("renderer", "RTX 3070 Ti Laptop GPU"),
                           ("renderer", "RTX 3060 Laptop GPU"), ("renderer", "llvmpipe"),
                           ("shader", "off"), ("allow_unfocused", "true"), ("unfocused_frames", "2"),
                           ("framebuffer", "480x270"), ("warmup_s", "1"), ("run_status", "cancelled")]:
            self.assertNotEqual(town.target_run({**info, key: value}, 30_000, 0), "within budget")
