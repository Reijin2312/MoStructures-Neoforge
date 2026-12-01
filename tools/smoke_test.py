"""Verify the release JAR and exercise structure generation on a dedicated server."""
import argparse
from contextlib import contextmanager
import gzip
import json
from pathlib import Path
import re
import shutil
import socket
import struct
import subprocess
import sys
import tempfile
import time
from zipfile import ZipFile
import zlib

ROOT = Path(__file__).resolve().parents[1]
MOD = "mostructures"
CONFIG = "mostructures-config-v5.json5"
DATA = ROOT / "src/main/resources/data" / MOD
WORLDGEN = DATA / "worldgen"
SEED = 76183344
# Search origins close to each structure on the fixed seed. The locate and saved-start assertions
# still exercise world generation when a placement moves or a datapack adds a structure.
SEARCH_ORIGINS = {
    "air_balloon": (-1184, -1456),
    "barn_house": (-288, -416),
    "big_pyramid": (-2544, 0),
    "desert_abandoned_church": (-2400, -320),
    "ice_tower": (-320, 112),
    "jungle_pyramid": (-1792, -1280),
    "killer_bunny_castle": (-928, -1424),
    "lighthouse": (848, 2336),
    "moai": (-800, -816),
    "pillager_factory": (0, 160),
    "pillager_mines": (656, -560),
    "pirate_ship": (-1488, -960),
    "plains_abandoned_church": (-752, -1120),
    "savanna_abandoned_church": (2976, -2864),
    "snowy_abandoned_church": (-240, 32),
    "sphinx": (-2640, -352),
    "taiga_abandoned_church": (-1088, 992),
    "tavern": (-288, -352),
    "the_castle_in_the_sky": (-656, -1792),
    "villager_market": (-784, -880),
    "villager_tower": (-1264, 1392),
}


def resource_paths(directory, suffix):
    return [file.relative_to(directory).with_suffix("").as_posix()
            for file in sorted(directory.rglob(f"*{suffix}"))]


def versioned_directory(singular, plural):
    directory = DATA / singular
    return directory if directory.is_dir() else DATA / plural


def verify_artifact():
    resources = ROOT / "src/main/resources"
    if not resources.exists():
        resources = ROOT / "common/src/main/resources"
    jar_dir = ROOT / "build/libs"
    artifacts = list(jar_dir.glob("mostructures-*.jar"))
    if len(artifacts) != 1:
        raise AssertionError(f"Run a clean build first. Expected one release JAR, found {artifacts}")
    structure_files = [file for file in (resources / "data" / MOD).rglob("*") if file.is_file()]
    assert any(file.suffix == ".nbt" for file in structure_files), "No structure templates"
    with ZipFile(artifacts[0]) as jar:
        for file in structure_files:
            name = file.relative_to(resources).as_posix()
            assert jar.read(name) == file.read_bytes(), f"Resource changed during packaging: {name}"
        assert jar.read("LICENSE"), "Missing LGPL license"
        assets = resources / "assets" / MOD
        for file in assets.rglob("*"):
            if file.is_file():
                assert jar.read(file.relative_to(resources).as_posix()) == file.read_bytes(), file
        metadata = next(name for name in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml") if name in jar.namelist())
        assert re.search(r'authors\s*=\s*"[^"]*Frqnny[^"]*Raijin', jar.read(metadata).decode()), metadata
    print(f"{artifacts[0].name}: verified {len(structure_files)} data files", flush=True)


def read_exact(connection, size):
    data = bytearray()
    while len(data) < size:
        chunk = connection.recv(size - len(data))
        if not chunk:
            raise ConnectionError("RCON connection closed")
        data.extend(chunk)
    return data


def receive(connection):
    size, = struct.unpack("<i", read_exact(connection, 4))
    if size < 10 or size > 65536:
        raise ValueError(f"Invalid RCON packet size: {size}")
    packet = read_exact(connection, size)
    request_id, kind = struct.unpack_from("<ii", packet)
    return request_id, kind, packet[8:-2].decode("utf-8")


def request(connection, request_id, kind, payload):
    packet = struct.pack("<ii", request_id, kind) + payload.encode() + b"\0\0"
    connection.sendall(struct.pack("<i", len(packet)) + packet)
    return receive(connection)


def rcon(port):
    connection = socket.create_connection(("127.0.0.1", port), timeout=180)
    request_id, kind, _ = request(connection, 1, 3, "local-smoke-test")
    if (request_id, kind) != (1, 2):
        connection.close()
        raise ConnectionError("RCON login failed")
    return connection


def command(connection, value):
    _, _, result = request(connection, 2, 2, value)
    print(f"{value} -> {result}", flush=True)
    return result


def prepare_run(directory):
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        port = listener.getsockname()[1]
    (directory / "eula.txt").write_text("eula=true\n")
    (directory / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port=0\nenable-rcon=true\nrcon.port={port}\n"
        f"rcon.password=local-smoke-test\nlevel-seed={SEED}\nview-distance=3\nsimulation-distance=3\n"
        "online-mode=false\npause-when-empty-seconds=-1\nmax-tick-time=-1\nregion-file-compression=deflate\n"
    )
    return port


def run_server(directory, check):
    port = prepare_run(directory)
    wrapper = str(ROOT / ("gradlew.bat" if sys.platform == "win32" else "gradlew"))
    arguments = [wrapper, "--console=plain", "runServer", f"-PsmokeRunDir={directory}"]
    log_path = directory / "console.log"
    print(f"Server log: {log_path}", flush=True)
    with log_path.open("wb") as output:
        process = subprocess.Popen(arguments, cwd=ROOT, stdout=output, stderr=subprocess.STDOUT)
        try:
            deadline = time.monotonic() + 300
            while time.monotonic() < deadline:
                log = log_path.read_text(encoding="utf-8", errors="replace")
                if process.poll() is not None:
                    raise RuntimeError(f"Server exited before checks:\n{log[-6000:]}")
                if "Done (" in log:
                    try:
                        connection = rcon(port)
                    except OSError:
                        time.sleep(1)
                        continue
                    with connection:
                        try:
                            return check(connection, log)
                        finally:
                            try:
                                command(connection, "stop")
                            except (ConnectionError, OSError):
                                pass
                time.sleep(1)
            raise TimeoutError(f"Server did not start:\n{log[-6000:]}")
        finally:
            try:
                process.wait(timeout=45)
            except subprocess.TimeoutExpired:
                if sys.platform == "win32":
                    subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"], check=False)
                else:
                    process.terminate()
                process.wait(timeout=15)


def read_chunk(directory, x, z):
    """Read the compressed chunk from Minecraft's region container."""
    chunk_x, chunk_z = x // 16, z // 16
    world = directory / "world"
    regions = world / "dimensions/minecraft/overworld/region"
    if not regions.is_dir():
        regions = world / "region"
    region = regions / f"r.{chunk_x // 32}.{chunk_z // 32}.mca"
    with region.open("rb") as stream:
        stream.seek(4 * (chunk_x % 32 + 32 * (chunk_z % 32)))
        offset = int.from_bytes(stream.read(3), "big")
        if offset == 0:
            raise LookupError("Chunk has not been written")
        stream.seek(offset * 4096)
        size = int.from_bytes(stream.read(4), "big")
        if stream.read(1) != b"\x02":
            raise ValueError("Expected a deflate-compressed region chunk")
        return zlib.decompress(stream.read(size - 1))


class NbtReader:
    """Decode gzipped structure templates and deflated chunk data in Java NBT format."""

    def __init__(self, data):
        self.data = data
        self.offset = 0

    def unpack(self, fmt):
        result = struct.unpack_from(">" + fmt, self.data, self.offset)[0]
        self.offset += struct.calcsize(">" + fmt)
        return result

    def string(self):
        size = self.unpack("H")
        start = self.offset
        self.offset += size
        # The checks use ASCII identifiers. Player-facing text may use modified UTF-8.
        return self.data[start:self.offset].decode("utf-8", errors="replace")

    def payload(self, tag):
        if tag in (1, 2, 3, 4, 5, 6):
            return self.unpack(" bhiqfd"[tag])
        if tag in (7, 11, 12):
            size = self.unpack("i")
            fmt = {7: "b", 11: "i", 12: "q"}[tag]
            if tag == 7:
                start = self.offset
                self.offset += size
                return self.data[start:self.offset]
            values = struct.unpack_from(f">{size}{fmt}", self.data, self.offset)
            self.offset += struct.calcsize(f">{size}{fmt}")
            return values
        if tag == 8:
            return self.string()
        if tag == 9:
            kind = self.unpack("B")
            return [self.payload(kind) for _ in range(self.unpack("i"))]
        if tag == 10:
            result = {}
            while kind := self.unpack("B"):
                name = self.string()
                result[name] = self.payload(kind)
            return result
        raise ValueError(f"Unknown NBT tag {tag}")

    def root(self):
        assert self.unpack("B") == 10, "NBT root must be a compound"
        self.string()
        return self.payload(10)


def overworld(connection, expression):
    return command(connection, f"execute in minecraft:overworld {expression}")


def wait_loaded(connection, positions):
    for x, z in sorted(set(positions)):
        deadline = time.monotonic() + 180
        while time.monotonic() < deadline:
            result = overworld(connection, f"if loaded {x} 100 {z}")
            if "test passed" in result.lower():
                break
            time.sleep(0.5)
        else:
            raise AssertionError(f"Chunk at {x}, {z} did not load")


def locate_structure(connection, name):
    x, z = SEARCH_ORIGINS.get(name, (0, 0))
    result = overworld(connection, f"positioned {x} 100 {z} run locate structure {MOD}:{name}")
    position = re.search(r"\[(-?\d+),\s*[^,]+,\s*(-?\d+)\]", result)
    assert position and f"{MOD}:{name}" in result, result
    return tuple(map(int, position.groups()))


def read_structure_starts(connection, directory, locations):
    positions = set(locations.values())
    for x, z in sorted(positions):
        overworld(connection, f"run forceload add {x} {z}")
    wait_loaded(connection, positions)
    command(connection, "save-all flush")
    starts = {}
    chunks = {}
    for name, (x, z) in sorted(locations.items()):
        chunk_pos = x // 16, z // 16
        if chunk_pos not in chunks:
            chunk = NbtReader(read_chunk(directory, x, z)).root()
            chunks[chunk_pos] = chunk["structures"]["starts"]
        start = chunks[chunk_pos].get(f"{MOD}:{name}", {})
        starts[name] = start.get("Children", [])
        print(f"{name} at {x}, {z}: {len(starts[name])} generated pieces", flush=True)
    for x, z in sorted(positions):
        overworld(connection, f"run forceload remove {x} {z}")
    return starts


def template_locations(element):
    location = element.get("location", "")
    if location.startswith(f"{MOD}:"):
        yield location
    for child in element.get("elements", []):
        yield from template_locations(child)


def verify_templates_and_loot(connection):
    templates = versioned_directory("structure", "structures")
    names = resource_paths(templates, ".nbt")
    dimensions = []
    loot_names = resource_paths(versioned_directory("loot_table", "loot_tables"), ".json")
    loot_ids = {f"{MOD}:{name}" for name in loot_names}
    pool_directory = WORLDGEN / "template_pool"
    pools = {f"{MOD}:{name}" for name in resource_paths(pool_directory, ".json")}
    active_templates = set()
    for file in pool_directory.rglob("*.json"):
        pool = json.loads(file.read_bytes())
        for entry in pool["elements"]:
            active_templates.update(template_locations(entry["element"]))
    template_ids = {f"{MOD}:{name}" for name in names}
    assert active_templates <= template_ids, active_templates - template_ids
    referenced_loot = set()
    for name in names:
        template = NbtReader(gzip.decompress((templates / f"{name}.nbt").read_bytes())).root()
        size = template["size"]
        assert len(size) == 3 and min(size) > 0 and template["blocks"], name
        dimensions.append(size)
        for block in template["blocks"]:
            nbt = block.get("nbt", {})
            loot = nbt.get("LootTable", "")
            if loot.startswith(f"{MOD}:"):
                referenced_loot.add(loot)
            pool = nbt.get("pool", "")
            if f"{MOD}:{name}" in active_templates and pool.startswith(f"{MOD}:"):
                assert pool in pools, (name, pool)
    assert loot_ids and referenced_loot <= loot_ids, referenced_loot - loot_ids
    max_x, max_y, max_z = map(max, zip(*dimensions))
    assert 160 + max_y < 320, "The highest template must fit inside the placement arena"
    overworld(connection, f"run forceload add 0 0 {max_x} {max_z}")
    wait_loaded(connection, ((x, z) for x in range(0, max_x + 1, 16) for z in range(0, max_z + 1, 16)))
    for name, (width, height, depth) in zip(names, dimensions):
        layers = max(1, 32768 // (width * depth))
        for y in range(160, 160 + height, layers):
            end_y = min(159 + height, y + layers - 1)
            overworld(connection, f"run fill 0 {y} 0 {width - 1} {end_y} {depth - 1} minecraft:air")
        result = overworld(connection, f"run place template {MOD}:{name} 0 160 0")
        assert "loaded template" in result.lower() or "placed template" in result.lower(), (name, result)
    for name in loot_names:
        # The pirate ship dispenser can legitimately roll zero fire charges.
        attempts = 16 if name == "pirate_ship_dispenser" else 1
        for _ in range(attempts):
            result = overworld(connection, f"run loot spawn 0 240 0 loot {MOD}:{name}")
            if not re.search(r"\bDropped 0 items?\b", result, re.IGNORECASE):
                break
        assert re.search(r"\bDropped [1-9]\d* (?:items?\b|\[)", result, re.IGNORECASE), (name, result)
    print(f"Placed all {len(names)} templates and rolled all {len(loot_names)} loot tables", flush=True)


def rotated_coordinates(x, z, rotation):
    return {
        "NONE": (x, z),
        "CLOCKWISE_90": (-z, x),
        "CLOCKWISE_180": (-x, -z),
        "COUNTERCLOCKWISE_90": (z, -x),
    }[rotation]


def loot_positions(pieces):
    templates = versioned_directory("structure", "structures")
    for piece in pieces:
        element = piece.get("pool_element", {})
        location = element.get("location", "")
        if not location.startswith(f"{MOD}:"):
            continue
        path = templates / f"{location.split(':', 1)[1]}.nbt"
        template = NbtReader(gzip.decompress(path.read_bytes())).root()
        for block in template["blocks"]:
            nbt = block.get("nbt", {})
            table = nbt.get("LootTable")
            if not table:
                continue
            x, y, z = block["pos"]
            x, z = rotated_coordinates(x, z, piece["rotation"])
            x += piece["PosX"]
            z += piece["PosZ"]
            y += piece["PosY"]
            minimum_y, maximum_y = y, y
            if element.get("projection") == "terrain_matching":
                minimum_y, maximum_y = piece["BB"][1], piece["BB"][4]
            yield (x, y, z), table, nbt["id"], (minimum_y, maximum_y)


def verify_generated_loot(connection, directory, starts):
    chunks = {}
    total = 0

    def missing_containers(planned):
        for (x, y, z), table, container, (minimum_y, maximum_y) in planned:
            key = x // 16, z // 16
            if key not in chunks:
                try:
                    data = NbtReader(read_chunk(directory, x, z)).root()
                    chunks[key] = data.get("block_entities", [])
                except (FileNotFoundError, LookupError):
                    chunks[key] = []
            if not any(block.get("x") == x and block.get("z") == z
                       and minimum_y <= block["y"] <= maximum_y and block.get("id") == container
                       and block.get("LootTable") == table for block in chunks[key]):
                yield (x, y, z), table

    for name, pieces in starts.items():
        planned = list(loot_positions(pieces))
        missing = list(missing_containers(planned))
        if missing:
            positions = {(x // 16 * 16, z // 16 * 16) for (x, _, z), _ in missing}
            for x, z in sorted(positions):
                overworld(connection, f"run forceload add {x} {z}")
                chunks.pop((x // 16, z // 16), None)
            wait_loaded(connection, positions)
            command(connection, "save-all flush")
            missing = list(missing_containers(planned))
            for x, z in sorted(positions):
                overworld(connection, f"run forceload remove {x} {z}")
        assert not missing, f"{name}: missing generated loot containers {missing}"
        if planned:
            print(f"{name}: verified {len(planned)} generated loot containers", flush=True)
        total += len(planned)
    assert total > 0, "No generated loot containers checked"
    print(f"Verified the saved loot assignment of {total} generated containers", flush=True)


def check_datapack(log):
    assert "Failed to load datapacks" not in log
    assert "connectormod" not in log.lower() and "FabricLoaderBootstrap" not in log
    errors = [line for line in log.splitlines() if MOD in line.lower()
              and re.search(r"parsing error|failed to parse|couldn't parse|missing template|empty or non[- ]?existent pool",
                            line, re.IGNORECASE)]
    assert not errors, errors


def positive(connection, log, directory):
    check_datapack(log)
    structures = resource_paths(WORLDGEN / "structure", ".json")
    locations = {name: locate_structure(connection, name) for name in structures}
    starts = read_structure_starts(connection, directory, locations)
    missing = [name for name, pieces in starts.items() if not pieces]
    assert not missing, f"No generated pieces for {missing}"
    for name, pieces in starts.items():
        if name.endswith("_abandoned_church"):
            assert any("/village/plate/" not in piece.get("pool_element", {}).get("location", "")
                       and piece.get("pool_element", {}).get("location", "").startswith(f"{MOD}:abandoned/village/")
                       for piece in pieces), f"{name} generated a foundation without the church"
    verify_generated_loot(connection, directory, starts)
    verify_templates_and_loot(connection)
    print(f"Verified the saved starts and pieces of all {len(starts)} structures", flush=True)
    return locations


def config_entries(path):
    content = path.read_text(encoding="utf-8")
    return json.loads("\n".join(line for line in content.splitlines() if not line.lstrip().startswith("//")))["structureConfigEntries"]


@contextmanager
def temporary_world(prefix):
    build = (ROOT / "build").resolve()
    directory = Path(tempfile.mkdtemp(prefix=prefix, dir=build)).resolve()
    try:
        yield directory
    except Exception:
        print(f"Preserved failing world at {directory}", flush=True)
        raise
    else:
        if directory.parent != build or not directory.name.startswith(prefix):
            raise RuntimeError(f"Unexpected test directory {directory}")
        shutil.rmtree(directory)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--artifact-only", action="store_true")
    args = parser.parse_args()
    verify_artifact()
    if args.artifact_only:
        return
    with temporary_world("smoke-stock-") as initial:
        locations = run_server(initial, lambda connection, log: positive(connection, log, initial))
        entries = config_entries(initial / "config" / CONFIG)
        assert set(entries) == set(resource_paths(WORLDGEN / "structure_set", ".json")), entries
        assert all(entry["activated"] for entry in entries.values()), entries

    with temporary_world("smoke-config-") as edited:
        verify_legacy_config(edited, entries, locations)
    with temporary_world("smoke-invalid-config-") as malformed:
        verify_invalid_config(malformed, locations["moai"])
    print("Smoke checks passed", flush=True)


def verify_legacy_config(edited, entries, locations):
    (edited / "config").mkdir()
    overrides = {name: {"activated": False} for name in entries if name != "air_balloon"}
    overrides["air_balloon"] = {"activated": True, "spacing": 99, "separation": 41}
    overrides["ice_tower"] = {"activated": True, "spacing": 20, "separation": 20}
    # Omit an enabled entry to exercise backfilling for old config files.
    del overrides["tavern"]
    config_path = edited / "config" / CONFIG
    config_path.write_text("// Settings from an older version\n"
                           + json.dumps({"structureConfigEntries": overrides}, indent=2), encoding="utf-8")

    def verify_config(connection, log):
        check_datapack(log)
        for name, entry in overrides.items():
            if not entry["activated"]:
                assert re.search(rf"Disabled (?:{MOD}:)?{name} structure as requested", log), name
        assert "Applying structure placement overrides for air_balloon (spacing 99, separation 41)" in log
        assert re.search(rf"Ignoring invalid spacing and separation overrides for (?:{MOD}:)?ice_tower", log), log
        observed = config_entries(config_path)
        assert observed["tavern"]["activated"] is True, observed
        assert all(observed[name] == entry for name, entry in overrides.items()), observed

        revised = locate_structure(connection, "air_balloon")
        assert revised != locations["air_balloon"], "Valid spacing overrides must change the fixed-seed location"
        requested = {name: pos for name, pos in locations.items() if name not in {"air_balloon", "ice_tower", "tavern"}}
        requested["air_balloon"] = revised
        # The enabled structures can move when their neighboring sets are disabled.
        for name in ("ice_tower", "tavern"):
            requested[name] = locate_structure(connection, name)
        starts = read_structure_starts(connection, edited, requested)
        actual = {name for name, pieces in starts.items() if pieces}
        assert actual == {"tavern", "air_balloon", "ice_tower"}, actual

    run_server(edited, verify_config)



def verify_invalid_config(malformed, moai_location):
    (malformed / "config").mkdir()
    broken_path = malformed / "config" / CONFIG
    invalid_content = b'{"structureConfigEntries": {'
    broken_path.write_bytes(invalid_content)

    def verify_malformed_config(connection, log):
        check_datapack(log)
        assert "using the default settings" in log, log
        assert broken_path.read_bytes() == invalid_content, "The invalid config must be preserved"
        starts = read_structure_starts(connection, malformed, {"moai": moai_location})
        assert starts["moai"], "Default generation must remain enabled when config parsing fails"

    run_server(malformed, verify_malformed_config)


if __name__ == "__main__":
    main()
