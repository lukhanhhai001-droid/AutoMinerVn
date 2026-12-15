#!/usr/bin/env python3
"""Fail the build if an experimental broken Meteor settings mixin ships."""
from pathlib import Path
import json
import zipfile

ROOT = Path(__file__).resolve().parents[1]
JARS = sorted((ROOT / "baritone" / "dist").glob("*.jar"))
BAD_NAMES = {"MixinMeteorBaritoneSettings", "MixinMeteorBaritoneName"}
BAD_PREFIXES = ("MixinAutoMineVNBaritone",)

def is_bad(name: str) -> bool:
    return name in BAD_NAMES or name.startswith(BAD_PREFIXES)

def main() -> None:
    if not JARS:
        raise SystemExit("No JARs found in baritone/dist")

    for jar in JARS:
        with zipfile.ZipFile(jar) as archive:
            names = archive.namelist()
            config_path = "mixins.baritone-meteor.json"
            if config_path not in names:
                raise SystemExit(f"{jar.name}: missing {config_path}")
            config = json.loads(archive.read(config_path).decode("utf-8"))
            configured = [
                name
                for section in ("client", "mixins")
                for name in config.get(section, [])
                if is_bad(name)
            ]
            compiled = [
                name for name in names
                if name.endswith(".class")
                and any(
                    name.endswith("/" + bad + ".class")
                    for bad in BAD_NAMES
                )
                or name.endswith(".class")
                and "/MixinAutoMineVNBaritone" in name
            ]
            if configured or compiled:
                raise SystemExit(
                    f"{jar.name}: forbidden Meteor mixin found; "
                    f"config={configured}, classes={compiled}"
                )
        print(f"OK: {jar.name} contains no experimental Meteor settings mixin")

if __name__ == "__main__":
    main()
