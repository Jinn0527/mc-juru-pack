"""Run python -m unittest test_town from tools/town_local."""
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

    def test_profile_has_hardware_and_shader(self):
        fixture = self.root/"recording.zip"
        with ZipFile(fixture, "w") as archive:
            archive.writestr("system.txt", "Graphics Device: software\nLoaded Shaderpack: (off)\n")
            archive.writestr("client/profiling.txt", "[04] |   prepareFeatures(305/1) - 54.56%/25.73%\n")
        result = town.profile(fixture)
        self.assertEqual(result["prepareFeatures %"], 25.73)
        self.assertEqual(result["Graphics Device"], "software")
        self.assertEqual(result["Loaded Shaderpack"], "(off)")
