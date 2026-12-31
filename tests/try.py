#!/usr/bin/env python3
"""Runs kinds of custom.jar on a real Paper with JarSwap, the way MineKeep starts it, and says what works.

    ./gradlew :launcher:jar :starter:shadowJar :starter:thin
    python3 tests/try.py                     every kind
    python3 tests/try.py minestom fabric     only these

Needs Linux, Java 25 as "java", and about 3 GB of disk in ~/custom-jar-tests. By running it you agree to Minecraft's EULA
(https://aka.ms/MinecraftEULA), because it starts servers with eula=true. Everything listens on this machine only.
The player in here is made up. Never point it at MineKeep: bots are against the rules there.
"""
import json, pathlib, re, shutil, signal, socket, struct, subprocess, sys, time, urllib.parse, urllib.request, uuid

ROOT = pathlib.Path(__file__).resolve().parent.parent
TOP = pathlib.Path.home() / "custom-jar-tests"
PORT, RCON, PASSWORD = 25710, 25711, "try"
NEWEST = "26.4.1"
PLAYER = uuid.UUID("11111111-2222-4333-8444-555555555555")


# ---- Downloads ----

def get(url):
    ask = urllib.request.Request(url, headers={"User-Agent": "custom-jar-tests/1.0"})
    with urllib.request.urlopen(ask, timeout=120) as answer:
        return answer.read()


def ask(url):
    return json.loads(get(url))


def download(name, url):
    file = TOP / "jars" / name
    if not file.exists():
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_bytes(get(url))
    return file


def papermc(project, version):
    build = ask(f"https://fill.papermc.io/v3/projects/{project}/versions/{version}/builds/latest")
    return download(f"{project}-{version}-{build['id']}.jar", build["downloads"]["server:default"]["url"])


def vanilla(version):
    versions = ask("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")["versions"]
    about = ask(next(v["url"] for v in versions if v["id"] == version))
    return download(f"vanilla-{version}.jar", about["downloads"]["server"]["url"])


def fabric(version):
    loader = ask("https://meta.fabricmc.net/v2/versions/loader")[0]["version"]
    installer = ask("https://meta.fabricmc.net/v2/versions/installer")[0]["version"]
    return download(f"fabric-{version}-{loader}.jar", f"https://meta.fabricmc.net/v2/versions/loader/{version}/{loader}/{installer}/server/jar")


def modrinth(folder, project, version, loader):
    only = urllib.parse.urlencode({"game_versions": json.dumps([version]), "loaders": json.dumps([loader])})
    found = ask(f"https://api.modrinth.com/v2/project/{project}/version?{only}")
    file = found[0]["files"][0]
    put(download(file["filename"], file["url"]), folder / "mods" / file["filename"])


def put(source, target):
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy(source, target)


def install(folder, jar, *args):
    """What an installer of Forge and the like does at home, before anything is uploaded."""
    with open(folder / "installer.txt", "w") as out:
        subprocess.run(["java", "-jar", str(jar), *args], cwd=folder, stdout=out, stderr=out, check=True, timeout=900)


# ---- The kinds. Each puts its files into the server's folder ----

def minestom(folder):
    put(ROOT / "starter/build/libs/custom.jar", folder / "custom.jar")


def minestom_thin(folder):
    shutil.copytree(ROOT / "starter/build/thin", folder, dirs_exist_ok=True)


def minestom_classpath(folder):
    """No -jar at all."""
    shutil.copytree(ROOT / "starter/build/thin", folder, dirs_exist_ok=True)
    (folder / "custom.jar").rename(folder / "my server.jar")
    (folder / "jarswap.properties").write_text('jar=\nargs=-cp "my server.jar:custom-lib/*" starter.Main nogui\n')


def older_java(folder):
    """Paper 1.20.1 on a Java 17 that lies in the server's folder."""
    put(papermc("paper", "1.20.1"), folder / "custom.jar")
    packed = download("java17.tar.gz", "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jre/hotspot/normal/eclipse")
    (folder / "jre-17").mkdir()
    subprocess.run(["tar", "xzf", str(packed), "-C", str(folder / "jre-17"), "--strip-components=1"], check=True)
    (folder / "jarswap.properties").write_text("java=jre-17/bin/java\n")


def paper(folder):
    put(papermc("paper", "26.3"), folder / "custom.jar")


def purpur(folder):
    put(download("purpur-26.4.1.jar", f"https://api.purpurmc.org/v2/purpur/{NEWEST}/latest/download"), folder / "custom.jar")


def folia(folder):
    put(papermc("folia", "26.3"), folder / "custom.jar")


def just_vanilla(folder):
    put(vanilla(NEWEST), folder / "custom.jar")


def just_fabric(folder):
    put(fabric(NEWEST), folder / "custom.jar")


def fabric_forwarding(folder):
    put(fabric("1.21.8"), folder / "custom.jar")
    modrinth(folder, "fabricproxyplus", "1.21.8", "fabric")
    modrinth(folder, "fabric-api", "1.21.8", "fabric")


def quilt(folder):
    installer = re.search(r"<release>(.*?)</release>", get("https://maven.quiltmc.org/repository/release/org/quiltmc/quilt-installer/maven-metadata.xml").decode())[1]
    jar = download(f"quilt-installer-{installer}.jar", f"https://maven.quiltmc.org/repository/release/org/quiltmc/quilt-installer/{installer}/quilt-installer-{installer}.jar")
    install(folder, jar, "install", "server", NEWEST, "--download-server", f"--install-dir={folder}")
    (folder / "jarswap.properties").write_text("jar=quilt-server-launch.jar\n")


FORWARDING = '[forwarding]\nenabled = true\nmode = "LEGACY"\nsecret = ""\n'


def neoforge(folder):
    versions = ask("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge")["versions"]
    version = [v for v in versions if re.match(r"26\.2\.0\.", v)][-1]
    install(folder, download(f"neoforge-{version}.jar", f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{version}/neoforge-{version}-installer.jar"), "--install-server")
    modrinth(folder, "proxy-compatible-forge", "26.2", "neoforge")
    (folder / "config").mkdir(exist_ok=True)
    (folder / "config/proxy-compatible-forge.toml").write_text(FORWARDING)
    (folder / "jarswap.properties").write_text(f"jar=\nargs=@libraries/net/neoforged/neoforge/{version}/unix_args.txt nogui\n")


def forge(folder):
    version = "26.2-" + ask("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")["promos"]["26.2-latest"]
    install(folder, download(f"forge-{version}.jar", f"https://maven.minecraftforge.net/net/minecraftforge/forge/{version}/forge-{version}-installer.jar"), "--installServer")
    modrinth(folder, "proxy-compatible-forge", "26.2", "forge")
    (folder / "config").mkdir(exist_ok=True)
    (folder / "config/proxy-compatible-forge.toml").write_text(FORWARDING)
    (folder / "jarswap.properties").write_text(f"jar=forge-{version}-shim.jar\n")


def sponge(folder):
    base = "https://dl-api.spongepowered.org/v2/groups/org.spongepowered/artifacts/spongevanilla/versions"
    version = next(iter(ask(base + "?limit=1")["artifacts"]))
    url = next(a["downloadUrl"] for a in ask(f"{base}/{version}")["assets"] if a["classifier"] == "universal" and a["extension"] == "jar")
    put(download(f"sponge-{version}.jar", url), folder / "custom.jar")
    (folder / "config/sponge").mkdir(parents=True, exist_ok=True)
    (folder / "config/sponge/sponge.conf").write_text("modules {\n    ip-forwarding=true\n}\nip-forwarding {\n    mode=LEGACY\n}\n")


def nothing(folder):
    """No custom.jar at all: Paper has to start as if nothing was there."""


KINDS = {"minestom": minestom, "minestom-thin": minestom_thin, "minestom-classpath": minestom_classpath,
         "older-java": older_java, "paper": paper, "purpur": purpur, "folia": folia, "vanilla": just_vanilla,
         "fabric": just_fabric, "fabric-forwarding": fabric_forwarding, "quilt": quilt, "neoforge": neoforge, "forge": forge, "sponge": sponge,
         "nothing": nothing}


# ---- Minecraft's network ----

def varint(number):
    out = b""
    number &= 0xFFFFFFFF
    while True:
        byte, number = number & 0x7F, number >> 7
        out += bytes([byte | (0x80 if number else 0)])
        if not number:
            return out


def text(words):
    data = words.encode()
    return varint(len(data)) + data


class Connection:
    def __init__(self):
        self.socket = socket.create_connection(("127.0.0.1", PORT), 10)
        self.socket.settimeout(20)
        self.compressed = False

    def exactly(self, count):
        data = b""
        while len(data) < count:
            more = self.socket.recv(count - len(data))
            if not more:
                raise EOFError("the server hung up")
            data += more
        return data

    def number(self):
        value = shift = 0
        while True:
            byte = self.exactly(1)[0]
            value |= (byte & 0x7F) << shift
            shift += 7
            if not byte & 0x80:
                return value

    def send(self, packet, data=b""):
        body = varint(packet) + data
        if self.compressed:
            body = varint(0) + body
        self.socket.sendall(varint(len(body)) + body)

    def read(self):
        import io, zlib
        data = self.exactly(self.number())
        if self.compressed:
            size, data = split(data)
            if size:
                data = zlib.decompress(data)
        return split(data)


def split(data):
    value = shift = at = 0
    while True:
        byte = data[at]
        value |= (byte & 0x7F) << shift
        shift, at = shift + 7, at + 1
        if not byte & 0x80:
            return value, data[at:]


def status():
    c = Connection()
    c.send(0, varint(0) + text("localhost") + struct.pack(">H", PORT) + varint(1))
    c.send(0)
    _, data = c.read()
    return json.loads(split(data)[1])


def join(protocol, version):
    """Logs in as MineKeep's proxy does it, with who the player is behind the address, and a skin, which makes it long."""
    skin = [{"name": "textures", "value": "A" * 700, "signature": "B" * 684}]
    address = "\0".join(["localhost", "203.0.113.7", PLAYER.hex, json.dumps(skin)])
    # Since 26.4 compression only starts once the player has confirmed the login. Before that it started at once.
    late = tuple(map(int, re.search(r"(\d+)\.(\d+)", version).groups())) >= (26, 4)
    asked = False
    c = Connection()
    try:
        c.send(0, varint(protocol) + text(address) + struct.pack(">H", PORT) + varint(2))
        # Until 1.20.1 there was a yes or no in front of the player's own UUID.
        c.send(0, text("Tester") + (b"\1" if protocol < 764 else b"") + uuid.uuid4().bytes)
        while True:
            packet, data = c.read()
            if packet == 0:
                return "refused: " + data.decode(errors="replace")[:200]
            if packet == 1:
                return "refused: asks for encryption, so it is in online mode"
            if packet == 3:
                asked, c.compressed = True, not late
            elif packet == 4:
                number, _ = split(data)
                c.send(2, varint(number) + b"\0")
            elif packet == 2:
                if data[:16] != PLAYER.bytes:
                    return "wrong player: " + str(uuid.UUID(bytes=data[:16]))
                c.send(3)
                c.compressed = asked
                c.read()  # the first of what comes next, so the login really went through
                return "ok"
    except (OSError, EOFError) as e:
        return f"refused: {e}"


def rcon(command):
    with socket.create_connection(("127.0.0.1", RCON), 10) as s:
        s.settimeout(20)

        def one(kind, words):
            body = struct.pack("<ii", 7, kind) + words.encode() + b"\0\0"
            s.sendall(struct.pack("<i", len(body)) + body)
            size = struct.unpack("<i", s.recv(4, socket.MSG_WAITALL))[0]
            data = s.recv(size, socket.MSG_WAITALL)
            return struct.unpack("<i", data[:4])[0], data[8:-2].decode(errors="replace")

        if one(3, PASSWORD)[0] != 7:
            return "wrong password"
        return one(2, command)[1]


# ---- One try ----

def attempt(kind):
    folder = TOP / "servers" / kind
    shutil.rmtree(folder, ignore_errors=True)
    (folder / "plugins").mkdir(parents=True)
    put(papermc("paper", NEWEST), folder / "paper.jar")
    put(ROOT / "launcher/build/libs/JarSwap.jar", folder / "plugins/JarSwap.jar")
    (folder / "eula.txt").write_text("eula=true\n")
    (folder / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={PORT}\nonline-mode=false\nenforce-secure-profile=false\nmax-players=10\nmotd=Test\n"
        f"enable-rcon=true\nrcon.port={RCON}\nrcon.password={PASSWORD}\nview-distance=3\nsimulation-distance=3\nlevel-type=minecraft\\:flat\nwhite-list=false\n")
    # Both are what MineKeep has there. Newer versions of Paper read the second one.
    (folder / "spigot.yml").write_text("settings:\n  bungeecord: true\n")
    (folder / "config").mkdir()
    (folder / "config/paper-global.yml").write_text("proxies:\n  bungee-cord:\n    enabled: true\n    online-mode: true\n")
    KINDS[kind](folder)

    result, log = {}, folder / "out.txt"
    begin = time.time()
    with open(log, "wb") as out:
        server = subprocess.Popen(["java", "-Xms1G", "-Xmx1G", "-XX:+UseG1GC", "-jar", "paper.jar", "nogui"], cwd=folder,
                                  stdin=subprocess.PIPE, stdout=out, stderr=out)
    try:
        shown = None
        while time.time() - begin < 420 and server.poll() is None:
            if "Done (" in log.read_text(errors="replace"):
                try:
                    shown = status()
                    break
                except (OSError, EOFError, ValueError, IndexError):
                    pass
            time.sleep(1)
        if not shown:
            return {"starts": f"no, see {log}"}
        result["starts"] = f"ok, {time.time() - begin:.0f} s"
        line = pathlib.Path(f"/proc/{server.pid}/cmdline").read_text().split("\0")
        swapped = "-Djarswap.active=true" in line and "paper.jar" not in line
        result["swapped"] = "ok" if swapped != (kind == "nothing") else "NO"
        result["memory limit kept"] = "ok" if "-Xmx1G" in line else "NO"
        memory = re.search(r"VmRSS:\s+(\d+)", pathlib.Path(f"/proc/{server.pid}/status").read_text())
        result["memory"] = f"{int(memory[1]) // 1024} MB"
        result["version"] = shown["version"]["name"]
        result["join"] = join(shown["version"]["protocol"], shown["version"]["name"])
        result["remote console"] = "ok" if "players online" in (said := rcon("list")) else f"NO: {said}"
        server.stdin.write(b"list\n")
        server.stdin.flush()
        time.sleep(2)
        result["console"] = "ok" if "players online" in log.read_text(errors="replace").split("Done (")[-1] else "NO"
        result["logs/latest.log"] = "ok" if "Done (" in (folder / "logs/latest.log").read_text(errors="replace") else "NO"
    except Exception as e:
        result["error"] = repr(e)
    finally:
        if server.poll() is None:
            server.send_signal(signal.SIGTERM)
            try:
                result["stops"] = f"ok, code {server.wait(60)}"
            except subprocess.TimeoutExpired:
                server.kill()
                server.wait()
                result["stops"] = "NO"
    return result


if __name__ == "__main__":
    wanted = sys.argv[1:] or list(KINDS)
    results = {}
    for kind in wanted:
        try:
            results[kind] = attempt(kind)
        except Exception as e:
            results[kind] = {"error": repr(e)}
        print(kind, json.dumps(results[kind]), flush=True)
    (TOP / "results.json").write_text(json.dumps(results, indent=2))
