"""Check the fixed town model envelope used in TownVisibility.extent, without Minecraft."""
from itertools import product
import json
from math import dist
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[2] / "assets" / "jurumarble"
ORIGIN = (8, 8, 8)


def radius(element):
    rotation = element.get("rotation", {})
    # A rotation around a pivot preserves the distance to that pivot.
    # Bound every rotated vertex by the triangle inequality, in block units.
    assert not rotation.get("rescale"), "rescaled elements need a separate bound"
    pivot = rotation.get("origin", ORIGIN)
    corners = product(*zip(element["from"], element["to"]))
    return (dist(ORIGIN, pivot) + max(dist(pivot, point) for point in corners)) / 16


def check(name):
    item = json.loads((ASSETS / "items" / (name + ".json")).read_text(encoding="utf-8"))
    assert item["model"] == {"type": "minecraft:model", "model": "jurumarble:item/" + name}, name
    model = json.loads((ASSETS / "models" / "item" / (name + ".json")).read_text(encoding="utf-8"))
    assert "parent" not in model and "display" not in model, name
    bound = max(map(radius, model["elements"]))
    assert bound <= 1.25, (name, bound)
    print(f"{name}  {bound:.4f} <= 1.25")


if __name__ == "__main__":
    for key in ["shop_rug", *(f"town_{i}" for i in range(1, 7))]:
        check(key)
