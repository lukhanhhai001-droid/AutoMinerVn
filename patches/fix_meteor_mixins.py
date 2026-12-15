#!/usr/bin/env python3
"""Remove the experimental Meteor settings mixin that caused startup crashes.

The Baritone Meteor integration does not require this extra mixin for core
Baritone functionality. Keep localization in the source-level patch instead
of injecting a new Mixin class into Meteor's settings renderer.
"""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]
BARITONE = ROOT / "baritone"
CONFIG = BARITONE / "src/launch/resources/mixins.baritone-meteor.json"
MIXIN_DIR = BARITONE / "src/launch/java/baritone/launch/mixins"

BAD_NAMES = {
    "MixinMeteorBaritoneSettings",
    "MixinMeteorBaritoneName",
}
BAD_PREFIXES = (
    "MixinAutoMineVNBaritone",
)

def is_bad(name: str) -> bool:
    return name in BAD_NAMES or name.startswith(BAD_PREFIXES)

def main() -> None:
    if not CONFIG.is_file():
        raise SystemExit(f"Missing Mixin config: {CONFIG}")

    data = json.loads(CONFIG.read_text(encoding="utf-8"))
    removed = []
    for section in ("client", "mixins"):
        names = data.get(section, [])
        kept = []
        for name in names:
            if is_bad(name):
                removed.append(name)
            else:
                kept.append(name)
        data[section] = kept

    CONFIG.write_text(
        json.dumps(data, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    deleted = []
    if MIXIN_DIR.is_dir():
        for source in MIXIN_DIR.glob("*.java"):
            if is_bad(source.stem):
                source.unlink()
                deleted.append(source.name)

    print("Removed experimental Meteor mixin entries:", removed or "none")
    print("Removed experimental Mixin source files:", deleted or "none")

if __name__ == "__main__":
    main()
