"""Verify the release JAR and exercise structure generation on a dedicated server."""
import argparse
import json
from pathlib import Path
import re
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
    connection = socket.create_connection(("127.0.0.1", port), timeout=90)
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
        "rcon.password=local-smoke-test\nlevel-seed=76183344\nview-distance=3\nsimulation-distance=3\n"
        "online-mode=false\nmax-tick-time=-1\nregion-file-compression=deflate\n"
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


def assert_moai_start(connection, directory, x, z, expected):
    command(connection, f"execute in minecraft:overworld run forceload add {x} {z}")
    for _ in range(45):
        result = command(connection, f"execute in minecraft:overworld if loaded {x} 100 {z}")
        if "test passed" in result.lower():
            break
        time.sleep(1)
    else:
        raise AssertionError(f"Chunk {x}, {z} did not load")
    command(connection, "save-all flush")
    chunk = read_chunk(directory, x, z)
    # A start is an NBT compound named after the structure. References have a different NBT tag type.
    structure_id = b"mostructures:moai"
    start_tag = b"\x0a" + struct.pack(">H", len(structure_id)) + structure_id
    assert (start_tag in chunk) == expected, f"Unexpected Moai start at {x}, {z}: expected {expected}"
    print(f"Moai start at {x}, {z}: {expected}", flush=True)


def positive(connection, log, directory):
    assert "Failed to load datapacks" not in log
    parse_errors = re.findall(r"(?m)^.*(?:Parsing error|Failed to parse).*mostructures:.*$", log)
    assert not parse_errors, parse_errors
    result = command(connection, "execute in minecraft:overworld positioned 0 100 0 run locate structure mostructures:moai")
    assert "nearest" in result.lower() and "mostructures:moai" in result, result
    position = re.search(r"\[(-?\d+),\s*[^,]+,\s*(-?\d+)\]", result)
    assert position, result
    x, z = map(int, position.groups())
    assert_moai_start(connection, directory, x, z, True)
    command(connection, "execute in minecraft:overworld run forceload add 0 0")
    result = command(connection, "execute in minecraft:overworld run place template mostructures:moai/villager_moai 0 125 0")
    assert "loaded template" in result.lower() or "placed template" in result.lower(), result
    return x, z


def config_entries(path):
    content = path.read_text(encoding="utf-8")
    return json.loads("\n".join(line for line in content.splitlines() if not line.lstrip().startswith("//")))["structureConfigEntries"]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--artifact-only", action="store_true")
    args = parser.parse_args()
    verify_artifact()
    if args.artifact_only:
        return
    build = ROOT / "build"
    initial = Path(tempfile.mkdtemp(prefix="smoke-stock-", dir=build))
    x, z = run_server(initial, lambda connection, log: positive(connection, log, initial))
    entries = config_entries(initial / "config" / CONFIG)
    assert len(entries) >= 16, entries
    edited = Path(tempfile.mkdtemp(prefix="smoke-config-", dir=build))
    (edited / "config").mkdir()
    entries["moai"]["activated"] = False
    entries["air_balloon"].update({"spacing": 99, "separation": 41})
    config_path = edited / "config" / CONFIG
    config_path.write_text(json.dumps({"structureConfigEntries": entries}, indent=2), encoding="utf-8")

    def verify_config(connection, log):
        assert "Disabled moai structure as requested by config!" in log or "Disabled mostructures:moai structure as requested by config!" in log
        assert "Applying structure placement overrides for air_balloon (spacing 99, separation 41)" in log
        observed = config_entries(config_path)
        assert observed["moai"]["activated"] is False
        assert observed["air_balloon"]["spacing"] == 99
        assert observed["air_balloon"]["separation"] == 41
        assert_moai_start(connection, edited, x, z, False)

    run_server(edited, verify_config)
    print("Smoke checks passed", flush=True)


if __name__ == "__main__":
    main()
